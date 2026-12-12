package dev.ylh.vscode.model

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

data class MarketplaceExtension(
    val id: String,
    val name: String,
    val displayName: String,
    val publisher: String,
    val description: String,
    val version: String,
    val installs: Long
)

data class InstalledExtension(
    val id: String,
    val displayName: String,
    val publisher: String,
    val version: String
)

object Marketplace {

    private const val QUERY_URL = "https://marketplace.visualstudio.com/_apis/public/gallery/extensionquery"
    private const val VSIX_URL = "https://marketplace.visualstudio.com/_apis/public/gallery/publishers/"

    suspend fun search(text: String): List<MarketplaceExtension> = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put(
                "filters",
                JSONArray().put(
                    JSONObject()
                        .put(
                            "criteria",
                            JSONArray()
                                .put(JSONObject().put("filterType", 8).put("value", "Microsoft.VisualStudio.Code"))
                                .put(JSONObject().put("filterType", 10).put("value", text))
                                .put(JSONObject().put("filterType", 12).put("value", "4096"))
                        )
                        .put("pageNumber", 1)
                        .put("pageSize", 24)
                        .put("sortBy", 0)
                        .put("sortOrder", 0)
                )
            )
            .put("assetTypes", JSONArray())
            .put("flags", 914)
        val response = post(QUERY_URL, payload.toString())
        parse(response)
    }

    suspend fun install(extension: MarketplaceExtension, target: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val url = VSIX_URL + extension.publisher + "/vsextensions/" + extension.name + "/" + extension.version + "/vspackage"
            val temporary = File(target.parentFile, extension.id + ".vsix")
            download(url, temporary)
            if (target.exists()) {
                target.deleteRecursively()
            }
            target.mkdirs()
            extract(temporary, target)
            temporary.delete()
            val packageFile = File(target, "extension/package.json")
            if (!packageFile.exists()) {
                target.deleteRecursively()
                return@runCatching false
            }
            val meta = JSONObject()
                .put("id", extension.id)
                .put("displayName", extension.displayName)
                .put("publisher", extension.publisher)
                .put("version", extension.version)
            File(target, ".installed.json").writeText(meta.toString())
            true
        }.getOrDefault(false)
    }

    private fun parse(body: String): List<MarketplaceExtension> {
        val root = JSONObject(body)
        val results = root.optJSONArray("results") ?: return emptyList()
        val first = results.optJSONObject(0) ?: return emptyList()
        val items = first.optJSONArray("extensions") ?: return emptyList()
        val extensions = ArrayList<MarketplaceExtension>()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val publisher = item.optJSONObject("publisher")?.optString("publisherName").orEmpty()
            val name = item.optString("extensionName")
            val version = item.optJSONArray("versions")?.optJSONObject(0)?.optString("version").orEmpty()
            var installs = 0L
            val statistics = item.optJSONArray("statistics")
            if (statistics != null) {
                for (statIndex in 0 until statistics.length()) {
                    val stat = statistics.optJSONObject(statIndex) ?: continue
                    if (stat.optString("statisticName") == "install") {
                        installs = stat.optDouble("value", 0.0).toLong()
                    }
                }
            }
            extensions.add(
                MarketplaceExtension(
                    id = publisher + "." + name,
                    name = name,
                    displayName = item.optString("displayName", name),
                    publisher = publisher,
                    description = item.optString("shortDescription", ""),
                    version = version,
                    installs = installs
                )
            )
        }
        return extensions
    }

    private fun post(url: String, body: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 25000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "application/json;api-version=7.2-preview.1")
        connection.setRequestProperty("User-Agent", "VSCode-Android/1.150.0")
        connection.outputStream.use { it.write(body.toByteArray()) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        connection.disconnect()
        if (code !in 200..299) {
            throw IllegalStateException("Marketplace returned HTTP " + code)
        }
        return text
    }

    private fun download(url: String, target: File) {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = true
        connection.connectTimeout = 15000
        connection.readTimeout = 60000
        connection.setRequestProperty("Accept", "application/octet-stream")
        connection.setRequestProperty("User-Agent", "VSCode-Android/1.150.0")
        val code = connection.responseCode
        if (code !in 200..299) {
            connection.disconnect()
            throw IllegalStateException("Download failed with HTTP " + code)
        }
        connection.inputStream.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        connection.disconnect()
    }

    private fun extract(archive: File, target: File) {
        ZipInputStream(FileInputStream(archive)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (name.contains("..")) {
                    continue
                }
                val output = File(target, name)
                if (entry.isDirectory) {
                    output.mkdirs()
                } else {
                    output.parentFile?.mkdirs()
                    output.outputStream().use { stream ->
                        zip.copyTo(stream)
                    }
                }
                zip.closeEntry()
            }
        }
    }
}
