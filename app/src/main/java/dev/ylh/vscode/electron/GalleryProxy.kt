package dev.ylh.vscode.electron

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipFile

class GalleryProxy(private val cacheDir: File) {

    private val api = "https://open-vsx.org/api"

    private val service = "http://127.0.0.1:8123/native/gallery"

    fun query(body: String): String {
        val request = runCatching { JSONObject(body) }.getOrNull() ?: return emptyResult()
        val filters = request.optJSONArray("filters") ?: return emptyResult()
        val filter = filters.optJSONObject(0) ?: return emptyResult()
        val criteria = filter.optJSONArray("criteria") ?: JSONArray()
        var text = ""
        var name = ""
        for (index in 0 until criteria.length()) {
            val item = criteria.optJSONObject(index) ?: continue
            when (item.optInt("filterType")) {
                7 -> name = item.optString("value")
                10 -> text = item.optString("value")
            }
        }
        if (name.isNotEmpty()) {
            val parts = name.split(".")
            if (parts.size >= 2) {
                val detail = fetchJson(api + "/" + parts[0] + "/" + parts.drop(1).joinToString("."))
                if (detail != null) {
                    return result(JSONArray().put(extension(detail)), 1)
                }
            }
        }
        val size = filter.optInt("pageSize", 50).coerceIn(1, 100)
        val page = filter.optInt("pageNumber", 1).coerceAtLeast(1)
        val offset = (page - 1) * size
        val searchUrl = api + "/-/search?query=" + URLEncoder.encode(text, "UTF-8") +
            "&size=" + size + "&offset=" + offset + "&includeAllVersions=false"
        val search = fetchJson(searchUrl) ?: return emptyResult()
        val items = search.optJSONArray("extensions") ?: JSONArray()
        val extensions = JSONArray()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            extensions.put(extension(item))
        }
        return result(extensions, search.optInt("totalSize", extensions.length()))
    }

    fun details(publisher: String, name: String): String? {
        val detail = fetchJson(api + "/" + publisher + "/" + name) ?: return null
        return extension(detail).toString()
    }

    fun versions(publisher: String, name: String): String? {
        val detail = fetchJson(api + "/" + publisher + "/" + name) ?: return null
        val version = versionObject(detail)
        return JSONObject().put("versions", JSONArray().put(version)).toString()
    }

    fun download(publisher: String, name: String, version: String): ByteArray? {
        val file = File(cacheDir, "gallery/" + publisher + "." + name + "-" + version + ".vsix")
        if (file.exists() && file.length() > 0L) {
            return file.readBytes()
        }
        var url = api + "/" + publisher + "/" + name + "/" + version + "/file/" +
            publisher + "." + name + "-" + version + ".vsix"
        if (version == "latest") {
            val detail = fetchJson(api + "/" + publisher + "/" + name) ?: return null
            val resolved = detail.optString("version")
            val files = detail.optJSONObject("files")
            val downloadUrl = files?.optString("download")
            if (!downloadUrl.isNullOrEmpty()) {
                url = downloadUrl
            } else {
                url = api + "/" + publisher + "/" + name + "/" + resolved + "/file/" +
                    publisher + "." + name + "-" + resolved + ".vsix"
            }
            file.parentFile?.mkdirs()
            val bytes = fetchBytes(url) ?: return null
            file.writeBytes(bytes)
            return bytes
        }
        val bytes = fetchBytes(url) ?: return null
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        return bytes
    }

    fun unpack(publisher: String, name: String, version: String, path: String): ByteArray? {
        val file = File(cacheDir, "gallery/" + publisher + "." + name + "-" + version + ".vsix")
        if (!file.exists()) {
            download(publisher, name, version) ?: return null
        }
        return runCatching {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry("extension/" + path.trimStart('/'))
                    ?: zip.getEntry(path.trimStart('/'))
                    ?: return null
                zip.getInputStream(entry).use { it.readBytes() }
            }
        }.getOrNull()
    }

    private fun extension(detail: JSONObject): JSONObject {
        val publisher = detail.optString("namespace")
        val name = detail.optString("name")
        val display = detail.optString("displayName", name)
        val files = detail.optJSONObject("files")
        val icon = files?.optString("icon") ?: ""
        val version = detail.optString("version")
        val engines = detail.optJSONObject("engines")
        val properties = JSONArray()
        if (engines != null && engines.has("vscode")) {
            properties.put(
                JSONObject()
                    .put("key", "Microsoft.VisualStudio.Code.Engine")
                    .put("value", engines.optString("vscode"))
            )
        }
        properties.put(
            JSONObject()
                .put("key", "Microsoft.VisualStudio.Code.ExtensionKind")
                .put("value", "web")
        )
        val versionFiles = JSONArray()
        if (icon.isNotEmpty()) {
            versionFiles.put(
                JSONObject()
                    .put("assetType", "Microsoft.VisualStudio.Services.Icons.Default")
                    .put("source", icon)
            )
        }
        val versionObject = JSONObject()
            .put("version", version)
            .put("targetPlatform", "web")
            .put("assetUri", service + "/" + publisher + "/" + name)
            .put("fallbackAssetUri", service + "/" + publisher + "/" + name)
            .put("lastUpdated", detail.optString("timestamp"))
            .put("files", versionFiles)
            .put("properties", properties)
        return JSONObject()
            .put("publisher", JSONObject()
                .put("publisherId", publisher)
                .put("publisherName", publisher)
                .put("displayName", detail.optString("namespaceDisplayName", publisher))
                .put("flags", "none"))
            .put("extensionId", identifier(publisher + "." + name))
            .put("extensionName", name)
            .put("displayName", display)
            .put("shortDescription", detail.optString("description"))
            .put("versions", JSONArray().put(versionObject))
            .put("statistics", JSONArray().put(
                JSONObject().put("statisticName", "install").put("value", detail.optLong("downloadCount"))
            ))
            .put("flags", "none")
    }

    private fun versionObject(detail: JSONObject): JSONObject {
        val extension = extension(detail)
        val versions = extension.optJSONArray("versions") ?: JSONArray()
        return versions.optJSONObject(0) ?: JSONObject()
    }

    private fun result(extensions: JSONArray, total: Int): String {
        val metadata = JSONArray().put(
            JSONObject()
                .put("metadataType", "ResultCount")
                .put("metadataItems", JSONArray().put(
                    JSONObject().put("name", "TotalCount").put("count", total)
                ))
        )
        val entry = JSONObject().put("extensions", extensions).put("resultMetadata", metadata)
        return JSONObject().put("results", JSONArray().put(entry)).toString()
    }

    private fun emptyResult(): String = result(JSONArray(), 0)

    private fun identifier(value: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(value.toByteArray())
        digest[6] = ((digest[6].toInt() and 0x0f) or 0x30).toByte()
        digest[8] = ((digest[8].toInt() and 0x3f) or 0x80).toByte()
        var most = 0L
        var least = 0L
        for (index in 0 until 8) {
            most = (most shl 8) or (digest[index].toLong() and 0xff)
        }
        for (index in 8 until 16) {
            least = (least shl 8) or (digest[index].toLong() and 0xff)
        }
        return UUID(most, least).toString()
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
                readTimeout = 60000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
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
