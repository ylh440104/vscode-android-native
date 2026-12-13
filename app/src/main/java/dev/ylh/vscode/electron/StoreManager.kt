package dev.ylh.vscode.electron

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.ZipInputStream

class StoreManager(private val root: File, private val cacheDir: File) {

    private val api = "https://open-vsx.org/api"

    fun search(query: String, size: Int): JSONArray {
        val limit = size.coerceIn(1, 50)
        val url = api + "/-/search?query=" + URLEncoder.encode(query, "UTF-8") + "&size=" + limit
        val data = fetchJson(url) ?: return JSONArray()
        val items = data.optJSONArray("extensions") ?: return JSONArray()
        val result = JSONArray()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            result.put(
                JSONObject()
                    .put("id", item.optString("namespace") + "." + item.optString("name"))
                    .put("publisher", item.optString("namespace"))
                    .put("name", item.optString("name"))
                    .put("displayName", item.optString("displayName"))
                    .put("description", item.optString("description"))
                    .put("version", item.optString("version"))
                    .put("downloads", item.optLong("downloadCount"))
                    .put("icon", item.optJSONObject("files")?.optString("icon") ?: "")
            )
        }
        return result
    }

    fun install(publisher: String, name: String, version: String): JSONObject {
        val id = publisher + "." + name
        var resolved = version
        var downloadUrl = ""
        if (version == "latest" || version.isEmpty()) {
            val detail = fetchJson(api + "/" + publisher + "/" + name)
                ?: return JSONObject().put("ok", false).put("error", "extension not found")
            resolved = detail.optString("version")
            downloadUrl = detail.optJSONObject("files")?.optString("download") ?: ""
        }
        val vsix = File(cacheDir, "store/" + id + "-" + resolved + ".vsix")
        if (!vsix.exists() || vsix.length() == 0L) {
            val url = if (downloadUrl.isNotEmpty()) downloadUrl else
                api + "/" + publisher + "/" + name + "/" + resolved + "/file/" + id + "-" + resolved + ".vsix"
            val bytes = fetchBytes(url) ?: return JSONObject().put("ok", false).put("error", "download failed")
            vsix.parentFile?.mkdirs()
            vsix.writeBytes(bytes)
        }
        val target = File(root, id)
        target.deleteRecursively()
        target.mkdirs()
        runCatching {
            ZipInputStream(vsix.inputStream().buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val entryName = entry.name.removePrefix("extension/")
                    if (entry.isDirectory || entryName.isEmpty()) {
                        zip.closeEntry()
                        continue
                    }
                    val file = File(target, entryName)
                    if (!file.canonicalPath.startsWith(target.canonicalPath)) {
                        zip.closeEntry()
                        continue
                    }
                    file.parentFile?.mkdirs()
                    file.outputStream().use { output -> zip.copyTo(output) }
                    zip.closeEntry()
                }
            }
        }
        if (!File(target, "package.json").exists()) {
            target.deleteRecursively()
            return JSONObject().put("ok", false).put("error", "invalid extension package")
        }
        return JSONObject().put("ok", true).put("id", id).put("version", resolved)
    }

    fun installFromBytes(publisher: String, name: String, version: String, bytes: ByteArray): JSONObject {
        if (bytes.isEmpty()) {
            return JSONObject().put("ok", false).put("error", "empty package")
        }
        val id = publisher + "." + name
        val target = File(root, id)
        target.deleteRecursively()
        target.mkdirs()
        runCatching {
            ZipInputStream(bytes.inputStream().buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val entryName = entry.name.removePrefix("extension/")
                    if (entry.isDirectory || entryName.isEmpty()) {
                        zip.closeEntry()
                        continue
                    }
                    val file = File(target, entryName)
                    if (!file.canonicalPath.startsWith(target.canonicalPath)) {
                        zip.closeEntry()
                        continue
                    }
                    file.parentFile?.mkdirs()
                    file.outputStream().use { output -> zip.copyTo(output) }
                    zip.closeEntry()
                }
            }
        }
        if (!File(target, "package.json").exists()) {
            target.deleteRecursively()
            return JSONObject().put("ok", false).put("error", "invalid extension package")
        }
        return JSONObject().put("ok", true).put("id", id).put("version", version)
    }

    fun list(): JSONArray {
        val result = JSONArray()
        root.mkdirs()
        val directories = root.listFiles()?.filter { it.isDirectory } ?: emptyList()
        for (directory in directories) {
            val manifest = File(directory, "package.json")
            if (!manifest.exists()) {
                continue
            }
            val data = runCatching { JSONObject(manifest.readText()) }.getOrNull() ?: continue
            result.put(
                JSONObject()
                    .put("id", directory.name)
                    .put("displayName", data.optString("displayName", data.optString("name")))
                    .put("version", data.optString("version"))
                    .put("publisher", data.optString("publisher"))
            )
        }
        return result
    }

    fun remove(id: String): Boolean {
        val target = File(root, id)
        if (!target.exists()) {
            return false
        }
        return target.deleteRecursively()
    }

    fun file(id: String, relative: String): File? {
        val base = File(root, id)
        val file = File(base, relative).canonicalFile
        if (!file.absolutePath.startsWith(base.canonicalPath)) {
            return null
        }
        return file.takeIf { it.isFile }
    }

    private fun fetchJson(url: String): JSONObject? {
        val bytes = fetchBytes(url) ?: return null
        return runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrNull()
    }

    private fun fetchBytes(url: String): ByteArray? {
        var current = URL(url)
        var redirects = 0
        while (redirects < 6) {
            val connection = (current.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15000
                readTimeout = 120000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "vscode-android")
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location") ?: return null
                current = URL(current, location)
                redirects++
                connection.disconnect()
                continue
            }
            if (code != 200) {
                connection.disconnect()
                return null
            }
            val bytes = connection.inputStream.use { it.readBytes() }
            connection.disconnect()
            return bytes
        }
        return null
    }
}
