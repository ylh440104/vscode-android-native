package dev.ylh.vscode.electron

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import java.io.File

class ElectronActivity : ComponentActivity() {

    private lateinit var webView: WebView

    private lateinit var nativeFs: NativeFs

    private lateinit var toolchains: ToolchainManager

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            return@registerForActivityResult
        }
        Thread({
            val result = runCatching {
                contentResolver.openInputStream(uri)?.use { stream -> toolchains.install(stream) }
            }.getOrNull()
            android.util.Log.i("Toolchain", "import " + (result ?: "failed"))
        }, "extension-import").start()
        runCatching {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WebView.setWebContentsDebuggingEnabled(true)
        toolchains = ToolchainManager(this)
        val workspaceRoot = File(filesDir, "workspace")
        dev.ylh.vscode.model.Workspace(workspaceRoot).ensureSeed()
        dev.ylh.vscode.model.NativeGit(workspaceRoot).init()
        val rustToolchain = toolchains.toolchainFor("rust")
        val rustSysroot = rustToolchain?.sysroot()
        if (rustSysroot != null) {
            RustProject.ensure(workspaceRoot, rustSysroot)
        }
        var nativePort = 0
        nativeFs = NativeFs(workspaceRoot, { nativePort }, applicationInfo.nativeLibraryDir)
        val importPicker: () -> Unit = {
            runOnUiThread {
                runCatching { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
            }
        }
        val installFromPath: (String) -> org.json.JSONObject = { path ->
            val file = File(path).canonicalFile
            val allowed = file.absolutePath.startsWith(filesDir.canonicalPath) ||
                file.absolutePath.startsWith(cacheDir.canonicalPath)
            if (!allowed || !file.exists()) {
                org.json.JSONObject().put("ok", false).put("error", "path not allowed")
            } else {
                file.inputStream().use { stream -> toolchains.install(stream) }
            }
        }
        val catalog = ExtensionCatalog(toolchains, cacheDir)
        val gallery = GalleryProxy(cacheDir)
        val store = StoreManager(File(filesDir, "store-extensions"), cacheDir)
        val httpServer = NativeHttpServer(
            workspaceRoot,
            nativeFs,
            applicationInfo.nativeLibraryDir,
            toolchains,
            importPicker,
            installFromPath,
            catalog,
            gallery,
            store
        )
        httpServer.start()
        nativePort = httpServer.port
        webView = WebView(this)
        webView.setBackgroundColor(0xFF1E1E1E.toInt())
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }
        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
        webView.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                val url = request.url
                val path = url.path ?: return null
                if (url.host != "appassets.androidplatform.net") {
                    if (url.host?.endsWith("vscode-cdn.net") == true) {
                        val local = cdnLocalPath(path)
                        if (local != null) {
                            val assetPath = "vscode-official" + local
                            runCatching {
                                val stream = assets.open(assetPath)
                                return WebResourceResponse(
                                    mimeFor(assetPath),
                                    "utf-8",
                                    200,
                                    "OK",
                                    mapOf(
                                        "Access-Control-Allow-Origin" to "*",
                                        "Cross-Origin-Resource-Policy" to "cross-origin",
                                        "Cache-Control" to "no-cache"
                                    ),
                                    stream
                                )
                            }
                        }
                    }
                    return null
                }
                if (path.startsWith("/native/store/files/")) {
                    val rest = path.removePrefix("/native/store/files/")
                    val id = rest.substringBefore('/')
                    val relative = rest.substringAfter('/', "")
                    val file = store.file(id, relative)
                        ?: return WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            404,
                            "Not Found",
                            mapOf("Cache-Control" to "no-store"),
                            java.io.ByteArrayInputStream(ByteArray(0))
                        )
                    val mime = when {
                        relative.endsWith(".js") -> "application/javascript"
                        relative.endsWith(".json") -> "application/json"
                        relative.endsWith(".css") -> "text/css"
                        relative.endsWith(".html") -> "text/html"
                        relative.endsWith(".svg") -> "image/svg+xml"
                        relative.endsWith(".png") -> "image/png"
                        relative.endsWith(".md") -> "text/markdown"
                        else -> "text/plain"
                    }
                    return WebResourceResponse(mime, "utf-8", file.inputStream())
                }
                if (path == "/assets/vscode-official/index.html") {
                    val html = assets.open("vscode-official/index.html").use { it.readBytes().toString(Charsets.UTF_8) }
                    val injected = injectStoreExtensions(html, store)
                    return WebResourceResponse("text/html", "utf-8", java.io.ByteArrayInputStream(injected.toByteArray()))
                }
                if (path.startsWith("/native/")) {
                    return nativeFs.handle(path, url.query)
                }
                val asset = assetLoader.shouldInterceptRequest(url)
                if (asset != null) {
                    asset.responseHeaders = (asset.responseHeaders ?: emptyMap()) + mapOf(
                        "Access-Control-Allow-Origin" to "*",
                        "Cross-Origin-Resource-Policy" to "cross-origin"
                    )
                }
                return asset
            }
        }
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(ElectronBridge(this, webView), "ElectronNative")
        setContentView(webView)
        webView.loadUrl("https://appassets.androidplatform.net/assets/vscode-official/index.html")
        webView.postDelayed({
            val script = "(function(){ if (window.__domProbe) { return 'already'; } window.__domProbe = setInterval(function(){ var info = ['win:' + window.innerWidth + 'x' + window.innerHeight + '@' + window.devicePixelRatio]; var frames = document.querySelectorAll('iframe'); for (var i = 0; i < frames.length; i++) { var f = frames[i]; var r = f.getBoundingClientRect(); var s = f.src || ''; info.push('if:' + Math.round(r.x) + ',' + Math.round(r.y) + ',' + Math.round(r.width) + 'x' + Math.round(r.height) + ':' + s.slice(-60)); } var wv = document.querySelectorAll('[class*=webview]'); for (var j = 0; j < wv.length; j++) { var e = wv[j]; var q = e.getBoundingClientRect(); if (q.width > 0 || q.height > 0) { info.push('wv:' + String(e.className).slice(0, 40) + ':' + Math.round(q.x) + ',' + Math.round(q.y) + ',' + Math.round(q.width) + 'x' + Math.round(q.height)); } } var labels = ['AI 助手', 'AI 模型设置', 'AI 模型']; for (var k = 0; k < labels.length; k++) { var all = document.querySelectorAll('*'); for (var m = 0; m < all.length; m++) { var t = all[m]; if (t.children.length === 0 && (t.textContent || '').trim() === labels[k]) { var p = t.getBoundingClientRect(); info.push('lbl:' + labels[k] + ':' + Math.round(p.x) + ',' + Math.round(p.y) + ',' + Math.round(p.width) + 'x' + Math.round(p.height)); break; } } } var text = (document.body.innerText || '').replace(/\\s+/g, ' ').slice(0, 160); console.log('[domprobe] ' + info.join(' | ') + ' || ' + text); }, 10000); return 'installed'; })()"
            webView.evaluateJavascript(script) { value -> android.util.Log.i("DomProbe", "install=" + value) }
        }, 40000)
    }

    private fun injectStoreExtensions(html: String, store: StoreManager): String {
        val items = store.list()
        if (items.length() == 0) {
            return html
        }
        val builder = StringBuilder()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val id = item.optString("id")
            if (id.isEmpty()) {
                continue
            }
            builder.append("{\"scheme\":\"https\",\"authority\":\"appassets.androidplatform.net\",\"path\":\"/native/store/files/")
                .append(id)
                .append("\"},")
        }
        if (builder.isEmpty()) {
            return html
        }
        val officialMarker = "globalThis.__ANDROID_STORE_EXTENSIONS__ = ["
        val officialPosition = html.indexOf(officialMarker)
        if (officialPosition >= 0) {
            val insert = officialPosition + officialMarker.length
            val payload = builder.toString().removeSuffix(",")
            return html.substring(0, insert) + payload + html.substring(insert)
        }
        val marker = "\"additionalBuiltinExtensions\": ["
        val position = html.indexOf(marker)
        if (position < 0) {
            return html
        }
        val insert = position + marker.length
        return html.substring(0, insert) + builder.toString() + html.substring(insert)
    }

    private fun cdnLocalPath(path: String): String? {
        val outIndex = path.indexOf("/out/")
        if (outIndex >= 0) {
            return path.substring(outIndex)
        }
        val extensionIndex = path.indexOf("/extensions/")
        if (extensionIndex >= 0) {
            return path.substring(extensionIndex)
        }
        if (path.endsWith("/product.json")) {
            return "/product.json"
        }
        return null
    }

    private fun mimeFor(path: String): String = when {
        path.endsWith(".js") || path.endsWith(".mjs") -> "application/javascript"
        path.endsWith(".css") -> "text/css"
        path.endsWith(".html") -> "text/html"
        path.endsWith(".json") -> "application/json"
        path.endsWith(".svg") -> "image/svg+xml"
        path.endsWith(".png") -> "image/png"
        path.endsWith(".wasm") -> "application/wasm"
        path.endsWith(".ttf") -> "font/ttf"
        path.endsWith(".woff2") -> "font/woff2"
        else -> "application/octet-stream"
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}