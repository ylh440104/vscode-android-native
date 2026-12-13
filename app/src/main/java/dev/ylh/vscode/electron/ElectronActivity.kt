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
        if (!dev.ylh.vscode.model.GitRepo(workspaceRoot).isRepository()) {
            dev.ylh.vscode.model.GitRepo(workspaceRoot).init()
        }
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
        val httpServer = NativeHttpServer(
            workspaceRoot,
            nativeFs,
            applicationInfo.nativeLibraryDir,
            toolchains,
            importPicker,
            installFromPath,
            catalog,
            gallery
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
                    return null
                }
                if (path.startsWith("/native/")) {
                    return nativeFs.handle(path, url.query)
                }
                return assetLoader.shouldInterceptRequest(url)
            }
        }
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(ElectronBridge(this, webView), "ElectronNative")
        setContentView(webView)
        webView.loadUrl("https://appassets.androidplatform.net/assets/vscode/index.html")
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
