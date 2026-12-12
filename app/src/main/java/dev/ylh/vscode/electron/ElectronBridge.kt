package dev.ylh.vscode.electron

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ElectronBridge(private val context: Context, private val webView: WebView) {

    @JavascriptInterface
    fun invoke(channel: String, argsJson: String): String {
        return runCatching { handle(channel, parse(argsJson)) }
            .getOrElse { failure(it.message) }
    }

    @JavascriptInterface
    fun send(channel: String, argsJson: String) {
        runCatching {
            val args = parse(argsJson)
            when (channel) {
                "shell:openExternal" -> openExternal(args.optString(0))
                "app:quit" -> (context as? android.app.Activity)?.runOnUiThread { (context as android.app.Activity).finish() }
                "dialog:message" -> toast(args.optString(0) + ": " + args.optString(1))
                "window:title" -> (context as? android.app.Activity)?.runOnUiThread {
                    (context as android.app.Activity).title = args.optString(0)
                }
            }
        }
    }

    private fun handle(channel: String, args: JSONArray): String {
        return when (channel) {
            "app:version" -> JSONObject()
                .put("version", "1.150.0")
                .put("platform", "android")
                .put("arch", "arm64")
                .put("electron", "34.2.0")
                .put("chrome", chromiumVersion())
                .toString()

            "app:path" -> JSONObject().put("path", pathFor(args.optString(0)).absolutePath).toString()

            "fs:read" -> {
                val file = pathFor(args.optString(0))
                JSONObject()
                    .put("path", file.absolutePath)
                    .put("data", runCatching { file.readText() }.getOrDefault(""))
                    .toString()
            }

            "fs:write" -> {
                val file = pathFor(args.optString(0))
                file.parentFile?.mkdirs()
                file.writeText(args.optString(1))
                JSONObject().put("ok", true).put("path", file.absolutePath).toString()
            }

            "fs:list" -> {
                val directory = pathFor(args.optString(0))
                val names = JSONArray()
                directory.listFiles()?.sortedBy { it.name }?.forEach { names.put(it.name + if (it.isDirectory) "/" else "") }
                JSONObject().put("path", directory.absolutePath).put("entries", names).toString()
            }

            "shell:openExternal" -> {
                openExternal(args.optString(0))
                JSONObject().put("ok", true).toString()
            }

            "dialog:message" -> {
                toast(args.optString(0) + ": " + args.optString(1))
                JSONObject().put("ok", true).toString()
            }

            else -> failure("unknown channel " + channel)
        }
    }

    private fun pathFor(name: String): File {
        val root = File(context.filesDir, "electron")
        if (!root.exists()) {
            root.mkdirs()
        }
        return when (name) {
            "userData", "" -> root
            "temp" -> context.cacheDir
            "home" -> context.filesDir
            else -> {
                val candidate = File(name)
                if (candidate.isAbsolute) {
                    if (candidate.absolutePath.startsWith(context.filesDir.absolutePath)) candidate else File(root, candidate.name)
                } else {
                    File(root, name)
                }
            }
        }
    }

    private fun openExternal(url: String) {
        if (url.isEmpty()) {
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    private fun toast(message: String) {
        (context as? android.app.Activity)?.runOnUiThread {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun chromiumVersion(): String {
        return runCatching {
            val packageInfo = context.packageManager.getPackageInfo("com.google.android.webview", 0)
            packageInfo.versionName ?: ""
        }.getOrDefault("")
    }

    private fun parse(json: String): JSONArray {
        return runCatching { JSONArray(json) }.getOrElse { JSONArray() }
    }

    private fun failure(message: String?): String {
        return JSONObject().put("error", message ?: "bridge failure").toString()
    }
}
