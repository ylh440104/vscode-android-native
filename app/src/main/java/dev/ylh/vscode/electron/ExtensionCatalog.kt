package dev.ylh.vscode.electron

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class ExtensionCatalog(private val toolchains: ToolchainManager, private val cacheDir: File) {

    private val base = "https://github.com/ylh440104/vscode-android-native/releases/download/toolchains/"

    private val entries = listOf(
        Entry("go", "Go 语言支持", "go-toolchain.zip"),
        Entry("rust", "Rust 语言支持", "rust-toolchain.zip")
    )

    private class Entry(val id: String, val name: String, val file: String)

    fun available(): JSONArray {
        val installed = installedIds()
        val result = JSONArray()
        for (entry in entries) {
            result.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("name", entry.name)
                    .put("file", entry.file)
                    .put("url", base + entry.file)
                    .put("installed", installed.contains(entry.id))
            )
        }
        return result
    }

    fun download(id: String): JSONObject {
        val entry = entries.firstOrNull { it.id == id }
            ?: return JSONObject().put("ok", false).put("error", "unknown extension")
        val target = File(cacheDir, entry.file)
        target.parentFile?.mkdirs()
        var connection: HttpURLConnection? = null
        try {
            var current = URL(base + entry.file)
            var redirects = 0
            while (redirects < 6) {
                connection = (current.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 30000
                    readTimeout = 120000
                    requestMethod = "GET"
                }
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location") ?: break
                    current = URL(current, location)
                    redirects++
                    connection.disconnect()
                    continue
                }
                if (code != 200) {
                    return JSONObject().put("ok", false).put("error", "http " + code)
                }
                connection.inputStream.use { input ->
                    target.outputStream().use { output -> input.copyTo(output, 1024 * 64) }
                }
                break
            }
        } catch (error: Exception) {
            return JSONObject().put("ok", false).put("error", error.message ?: "download failed")
        } finally {
            connection?.disconnect()
        }
        if (!target.exists() || target.length() == 0L) {
            return JSONObject().put("ok", false).put("error", "empty download")
        }
        val result = target.inputStream().use { stream -> toolchains.install(stream) }
        target.delete()
        return result
    }

    private fun installedIds(): Set<String> {
        val items = toolchains.list()
        val ids = HashSet<String>()
        for (index in 0 until items.length()) {
            ids.add(items.optJSONObject(index)?.optString("id") ?: "")
        }
        return ids
    }
}
