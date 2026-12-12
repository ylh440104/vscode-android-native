package dev.ylh.vscode.electron

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.KeyEvent
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import java.io.File

class ElectronActivity : ComponentActivity() {

    private lateinit var webView: WebView

    private lateinit var nativeFs: NativeFs

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WebView.setWebContentsDebuggingEnabled(true)
        installToolchains()
        val workspaceRoot = File(filesDir, "workspace")
        dev.ylh.vscode.model.Workspace(workspaceRoot).ensureSeed()
        if (!dev.ylh.vscode.model.GitRepo(workspaceRoot).isRepository()) {
            dev.ylh.vscode.model.GitRepo(workspaceRoot).init()
        }
        var nativePort = 0
        nativeFs = NativeFs(
            workspaceRoot,
            { nativePort },
            applicationInfo.nativeLibraryDir,
            File(filesDir, "goroot").absolutePath
        )
        val httpServer = NativeHttpServer(workspaceRoot, nativeFs, applicationInfo.nativeLibraryDir)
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

    private fun installGoRoot() {
        val target = File(filesDir, "goroot")
        if (File(target, "src").exists()) {
            return
        }
        runCatching {
            assets.open("goroot.zip").use { input ->
                java.util.zip.ZipInputStream(input.buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        val file = File(target, entry.name)
                        if (entry.isDirectory) {
                            file.mkdirs()
                        } else {
                            file.parentFile?.mkdirs()
                            file.outputStream().use { output -> zip.copyTo(output) }
                        }
                        zip.closeEntry()
                    }
                }
            }
        }
    }

    private fun installGoBinary() {
        val target = File(filesDir, "goroot/bin")
        target.mkdirs()
        val go = File(target, "go")
        if (go.exists()) {
            return
        }
        runCatching {
            val source = File(applicationInfo.nativeLibraryDir, "libgo.so")
            if (!source.exists()) {
                return
            }
            try {
                java.nio.file.Files.createSymbolicLink(go.toPath(), source.toPath())
            } catch (error: Exception) {
                source.inputStream().use { input ->
                    go.outputStream().use { output -> input.copyTo(output) }
                }
                go.setExecutable(true)
            }
        }
    }

    private fun installGoTools() {
        val target = File(filesDir, "goroot/pkg/tool/android_arm64")
        target.mkdirs()
        for (name in listOf("compile", "asm", "link", "pack", "cgo", "addr2line", "buildid", "nm", "objdump", "cover", "vet", "fix")) {
            val source = File(applicationInfo.nativeLibraryDir, "libgo_tool_" + name + ".so")
            if (!source.exists()) {
                continue
            }
            val link = File(target, name)
            if (link.exists()) {
                link.delete()
            }
            runCatching {
                java.nio.file.Files.createSymbolicLink(link.toPath(), source.toPath())
            }
        }
    }

    private fun installToolchains() {
        installGoRoot()
        installGoBinary()
        installGoTools()
        val target = File(filesDir, "toolchains")
        target.mkdirs()
        val names = assets.list("toolchains") ?: return
        for (name in names) {
            val file = File(target, name)
            if (file.exists() && file.length() > 0L) {
                file.setExecutable(true)
                continue
            }
            runCatching {
                assets.open("toolchains/" + name).use { input ->
                    file.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                file.setExecutable(true)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
