package dev.ylh.vscode.electron

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.util.Locale

class NativeHttpServer(
    private val root: File,
    private val fs: NativeFs,
    libraryDir: String = "",
    private val toolchains: ToolchainManager? = null,
    private val requestImport: (() -> Unit)? = null,
    private val installFromPath: ((String) -> JSONObject)? = null,
    private val catalog: ExtensionCatalog? = null,
    private val gallery: GalleryProxy? = null,
    private val store: StoreManager? = null
) {

    private val lsp = LspServer(root)

    private val bridge = LspBridge(root, libraryDir, toolchains)

    private var serverSocket: ServerSocket? = null

    var port: Int = 0
        private set

    fun start() {
        val server = runCatching { ServerSocket(8123) }.getOrElse { ServerSocket(0) }
        serverSocket = server
        port = server.localPort
        android.util.Log.i("LspBridge", "native http on " + port)
        Thread({
            while (!server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                Thread { handle(client) }.start()
            }
        }, "native-http").start()
    }

    fun stop() {
        runCatching { serverSocket?.close() }
    }

    private fun handle(client: Socket) {
        runCatching {
            client.use { connection ->
                val input = BufferedInputStream(connection.getInputStream())
                val requestLine = readLine(input) ?: return@use
                val parts = requestLine.split(" ")
                if (parts.size < 2) {
                    return@use
                }
                val method = parts[0]
                val target = parts[1]
                var contentLength = 0
                while (true) {
                    val line = readLine(input) ?: break
                    if (line.isEmpty()) {
                        break
                    }
                    if (line.lowercase(Locale.US).startsWith("content-length:")) {
                        contentLength = line.substringAfter(':').trim().toIntOrNull() ?: 0
                    }
                }
                val body = readBody(input, contentLength)
                if (method == "OPTIONS") {
                    val preflight = "HTTP/1.1 204 No Content\r\n" +
                        "Access-Control-Allow-Origin: *\r\n" +
                        "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n" +
                        "Access-Control-Allow-Headers: *\r\n" +
                        "Access-Control-Max-Age: 86400\r\n" +
                        "Content-Length: 0\r\n\r\n"
                    connection.getOutputStream().use { it.write(preflight.toByteArray()) }
                    return@use
                }
                val uri = runCatching { URI("http://127.0.0.1" + target) }.getOrNull()
                val path = uri?.path ?: ""
                val params = parseQuery(uri?.rawQuery)
                val response = when {
                    path == "/native/config" -> json(JSONObject().put("port", port).put("root", root.absolutePath))
                    path == "/native/fs/write" -> writeFile(params, body)
                    path == "/native/term/exec" -> exec(params)
                    path.startsWith("/native/term/") -> delegate(path, uri?.rawQuery)
                    path == "/native/lsp" -> lspReply(body)
                    path == "/native/lsp/send" -> bridgeSend(params, body)
                    path == "/native/lsp/poll" -> bridgePoll()
                    path == "/native/ext/list" -> extensionList()
                    path == "/native/ext/import" -> importExtension(params)
                    path == "/native/ext/remove" -> removeExtension(params)
                    path == "/native/ext/available" -> extensionAvailable()
                    path == "/native/store/search" -> storeSearch(params)
                    path == "/native/store/install" -> storeInstall(params)
                    path == "/native/store/list" -> storeList()
                    path == "/native/store/remove" -> storeRemove(params)
                    path == "/native/store/upload" -> storeUpload(params, body)
                    path == "/native/ai/config" -> aiConfig(body)
                    path == "/native/ai/providers" -> aiProviders(body)
                    path == "/native/ai/test" -> aiTest(body)
                    path == "/native/ai/chat" -> aiChat(body)
                    path == "/native/gallery" -> galleryQuery(body)
                    path.startsWith("/native/gallery/") -> galleryResource(path, body)
                    path.startsWith("/native/unpkg/") -> galleryUnpack(path)
                    path == "/native/ext/download" -> extensionDownload(params)
                    else -> delegate(path, uri?.rawQuery)
                }
                val header = "HTTP/1.1 " + response.status + " OK\r\n" +
                    "Content-Type: " + response.mime + "\r\n" +
                    "Content-Length: " + response.body.size + "\r\n" +
                    "Access-Control-Allow-Origin: *\r\n" +
                    "Access-Control-Allow-Headers: *\r\n" +
                    "Cache-Control: no-store\r\n" +
                    "Connection: close\r\n\r\n"
                val output = connection.getOutputStream()
                output.write(header.toByteArray())
                output.write(response.body)
                output.flush()
            }
        }.onFailure {
            android.util.Log.w("NativeHttp", it.message ?: "request failed")
        }
    }

    private fun extensionList(): Payload {
        val items = toolchains?.list() ?: JSONArray()
        return Payload(200, "application/json", JSONObject().put("items", items).toString().toByteArray())
    }

    private fun storeSearch(params: Map<String, String>): Payload {
        val manager = store ?: return Payload(200, "application/json", "{\"items\":[]}".toByteArray())
        val query = params["q"] ?: ""
        val size = params["size"]?.toIntOrNull() ?: 20
        return Payload(200, "application/json", JSONObject().put("items", manager.search(query, size)).toString().toByteArray())
    }

    private fun storeInstall(params: Map<String, String>): Payload {
        val manager = store ?: return Payload(200, "application/json", "{\"ok\":false}".toByteArray())
        val publisher = params["publisher"] ?: return Payload(400, "application/json", "{\"error\":\"missing publisher\"}".toByteArray())
        val name = params["name"] ?: return Payload(400, "application/json", "{\"error\":\"missing name\"}".toByteArray())
        val version = params["version"] ?: "latest"
        return Payload(200, "application/json", manager.install(publisher, name, version).toString().toByteArray())
    }

    private fun storeUpload(params: Map<String, String>, body: ByteArray): Payload {
        val manager = store ?: return Payload(200, "application/json", "{\"ok\":false}".toByteArray())
        val publisher = params["publisher"] ?: return Payload(400, "application/json", "{\"error\":\"missing publisher\"}".toByteArray())
        val name = params["name"] ?: return Payload(400, "application/json", "{\"error\":\"missing name\"}".toByteArray())
        val version = params["version"] ?: ""
        return Payload(200, "application/json", manager.installFromBytes(publisher, name, version, body).toString().toByteArray())
    }

    private fun storeList(): Payload {
        val manager = store ?: return Payload(200, "application/json", "{\"items\":[]}".toByteArray())
        return Payload(200, "application/json", JSONObject().put("items", manager.list()).toString().toByteArray())
    }

    private fun storeRemove(params: Map<String, String>): Payload {
        val manager = store ?: return Payload(200, "application/json", "{\"ok\":false}".toByteArray())
        val id = params["id"] ?: return Payload(400, "application/json", "{\"error\":\"missing id\"}".toByteArray())
        return Payload(200, "application/json", JSONObject().put("ok", manager.remove(id)).toString().toByteArray())
    }

    private fun galleryQuery(body: ByteArray): Payload {
        android.util.Log.i("Gallery", "query " + String(body, Charsets.UTF_8).take(200))
        val proxy = gallery ?: return Payload(200, "application/json", "{\"results\":[]}".toByteArray())
        val result = proxy.query(String(body, Charsets.UTF_8))
        return Payload(200, "application/json", result.toByteArray())
    }

    private fun galleryResource(path: String, body: ByteArray): Payload {
        android.util.Log.i("Gallery", "get " + path)
        val proxy = gallery ?: return Payload(404, "application/json", ByteArray(0))
        val parts = path.removePrefix("/native/gallery/").split("/").filter { it.isNotEmpty() }
        if (parts.size < 2) {
            return Payload(404, "application/json", ByteArray(0))
        }
        val publisher = parts[0]
        val name = parts[1]
        if (parts.size == 2) {
            val details = proxy.details(publisher, name) ?: return Payload(404, "application/json", ByteArray(0))
            return Payload(200, "application/json", details.toByteArray())
        }
        if (parts.size == 3 && parts[2] == "versions") {
            val versions = proxy.versions(publisher, name) ?: return Payload(404, "application/json", ByteArray(0))
            return Payload(200, "application/json", versions.toByteArray())
        }
        if (parts.size >= 3) {
            val asset = parts[2]
            if (asset == "Microsoft.VisualStudio.Services.VSIXPackage") {
                val bytes = proxy.download(publisher, name, "latest")
                    ?: return Payload(404, "application/json", ByteArray(0))
                return Payload(200, "application/octet-stream", bytes)
            }
        }
        return Payload(404, "application/json", ByteArray(0))
    }

    private fun galleryUnpack(path: String): Payload {
        val proxy = gallery ?: return Payload(404, "application/json", ByteArray(0))
        val parts = path.removePrefix("/native/unpkg/").split("/")
        if (parts.size < 4) {
            return Payload(404, "application/json", ByteArray(0))
        }
        val publisher = parts[0]
        val name = parts[1]
        val version = parts[2]
        val relative = parts.drop(3).joinToString("/")
        val bytes = proxy.unpack(publisher, name, version, relative)
            ?: return Payload(404, "application/json", ByteArray(0))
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
        return Payload(200, mime, bytes)
    }

    private fun extensionAvailable(): Payload {
        val items = catalog?.available() ?: JSONArray()
        return Payload(200, "application/json", JSONObject().put("items", items).toString().toByteArray())
    }

    private fun extensionDownload(params: Map<String, String>): Payload {
        val id = params["id"] ?: return Payload(400, "application/json", "{\"error\":\"missing id\"}".toByteArray())
        val downloader = catalog
            ?: return Payload(200, "application/json", "{\"ok\":false,\"error\":\"unavailable\"}".toByteArray())
        return Payload(200, "application/json", downloader.download(id).toString().toByteArray())
    }

    private fun importExtension(params: Map<String, String>): Payload {
        val path = params["path"]
        if (path != null) {
            val installer = installFromPath
                ?: return Payload(200, "application/json", "{\"ok\":false,\"error\":\"unavailable\"}".toByteArray())
            return Payload(200, "application/json", installer.invoke(path).toString().toByteArray())
        }
        if (requestImport == null) {
            return Payload(200, "application/json", "{\"ok\":false,\"error\":\"unavailable\"}".toByteArray())
        }
        requestImport.invoke()
        return Payload(200, "application/json", "{\"ok\":true}".toByteArray())
    }

    private fun removeExtension(params: Map<String, String>): Payload {
        val id = params["id"] ?: return Payload(400, "application/json", "{\"error\":\"missing id\"}".toByteArray())
        val removed = toolchains?.remove(id) ?: false
        return Payload(200, "application/json", JSONObject().put("ok", removed).toString().toByteArray())
    }

    private fun bridgeSend(params: Map<String, String>, body: ByteArray): Payload {
        android.util.Log.i("LspBridge", "send " + body.size + " bytes for " + (params["language"] ?: ""))
        bridge.send(params["language"] ?: "", String(body, Charsets.UTF_8))
        return Payload(200, "application/json", "{}".toByteArray())
    }

    private fun bridgePoll(): Payload {
        val messages = JSONArray()
        for (item in bridge.poll()) {
            messages.put(
                JSONObject()
                    .put("language", item.language)
                    .put("message", JSONObject(item.payload))
            )
        }
        return Payload(200, "application/json", JSONObject().put("messages", messages).toString().toByteArray())
    }

    private fun lspReply(body: ByteArray): Payload {
        val reply = lsp.handle(String(body, Charsets.UTF_8))
        return Payload(200, "application/json", (reply ?: "{}").toByteArray())
    }

    private fun delegate(path: String, query: String?): Payload {
        val response = fs.handle(path, query)
        val body = runCatching { response.data?.readBytes() ?: ByteArray(0) }.getOrDefault(ByteArray(0))
        return Payload(response.statusCode, response.mimeType ?: "application/json", body)
    }

    private fun aiActiveView(): JSONObject {
        val provider = ModelStore.active(root) ?: return JSONObject()
        val pool = provider.optJSONArray("keyPool") ?: JSONArray()
        val firstKey = if (pool.length() > 0) pool.optJSONObject(0)?.optString("key") ?: "" else ""
        val family = ModelStore.family(provider)
        return JSONObject()
            .put("id", provider.optString("id"))
            .put("name", provider.optString("name"))
            .put("provider", if (family == "anthropic") "anthropic" else if (family == "gemini") "gemini" else "openai")
            .put("baseUrl", provider.optString("apiEndpoint"))
            .put("model", ModelStore.firstModel(provider))
            .put("key", firstKey)
            .put("type", provider.optString("type"))
    }

    private fun aiConfig(body: ByteArray): Payload {
        val text = body.toString(Charsets.UTF_8)
        if (text.isNotBlank()) {
            val request = runCatching { JSONObject(text) }.getOrNull()
            if (request != null) {
                val store = ModelStore.load(root)
                var provider = ModelStore.active(root)
                if (provider == null) {
                    provider = ModelStore.upsert(root, JSONObject().put("name", "默认模型").put("type", "OPENAI_GENERIC"))
                }
                val updated = JSONObject(provider.toString())
                if (request.has("provider")) {
                    val family = request.optString("provider").lowercase()
                    updated.put(
                        "type",
                        when (family) {
                            "anthropic" -> "ANTHROPIC_GENERIC"
                            "gemini" -> "GEMINI_GENERIC"
                            else -> "OPENAI_GENERIC"
                        }
                    )
                }
                if (request.has("baseUrl")) {
                    updated.put("apiEndpoint", request.optString("baseUrl"))
                }
                if (request.has("model")) {
                    updated.put("modelName", request.optString("model"))
                }
                if (request.has("key")) {
                    val key = request.optString("key")
                    val pool = updated.optJSONArray("keyPool") ?: JSONArray()
                    if (key.isBlank()) {
                        updated.put("keyPool", JSONArray())
                    } else if (pool.length() == 0) {
                        updated.put(
                            "keyPool",
                            JSONArray().put(
                                JSONObject()
                                    .put("id", java.util.UUID.randomUUID().toString())
                                    .put("key", key)
                                    .put("name", "默认")
                                    .put("isEnabled", true)
                                    .put("availabilityStatus", "UNTESTED")
                                    .put("usageCount", 0)
                                    .put("lastUsed", 0)
                                    .put("errorCount", 0)
                            )
                        )
                    } else {
                        pool.optJSONObject(0)?.put("key", key)
                        updated.put("keyPool", pool)
                    }
                }
                ModelStore.upsert(root, updated)
            }
        }
        return Payload(200, "application/json", aiActiveView().toString().toByteArray())
    }

    private fun aiProviders(body: ByteArray): Payload {
        val text = body.toString(Charsets.UTF_8)
        if (text.isNotBlank()) {
            val request = runCatching { JSONObject(text) }.getOrNull()
            if (request != null) {
                when (request.optString("action")) {
                    "save" -> request.optJSONObject("provider")?.let { ModelStore.upsert(root, it) }
                    "delete" -> ModelStore.remove(root, request.optString("id"))
                    "activate" -> ModelStore.activate(root, request.optString("id"))
                    "import" -> ModelStore.importText(root, request.optString("text"))
                }
            }
        }
        return Payload(200, "application/json", ModelStore.load(root).toString().toByteArray())
    }

    private fun aiTest(body: ByteArray): Payload {
        val request = runCatching { JSONObject(body.toString(Charsets.UTF_8)) }.getOrNull() ?: JSONObject()
        val messages = JSONArray().put(JSONObject().put("role", "user").put("content", "ping"))
        val result = AiClient.chat(root, messages, JSONArray(), 32, request.optString("id"))
        return Payload(200, "application/json", result.toString().toByteArray())
    }

    private fun aiChat(body: ByteArray): Payload {
        val request = runCatching { JSONObject(body.toString(Charsets.UTF_8)) }.getOrNull()
            ?: return Payload(400, "application/json", "{\"ok\":false,\"error\":\"invalid body\"}".toByteArray())
        val messages = request.optJSONArray("messages") ?: JSONArray()
        val tools = request.optJSONArray("tools") ?: JSONArray()
        val maxTokens = request.optInt("maxTokens", 0)
        val providerId = request.optString("providerId")
        return Payload(200, "application/json", AiClient.chat(root, messages, tools, maxTokens, providerId).toString().toByteArray())
    }

    private fun writeFile(params: Map<String, String>, body: ByteArray): Payload {
        val path = params["path"] ?: return Payload(400, "application/json", "{\"error\":\"missing path\"}".toByteArray())
        val relative = path.trimStart('/')
        val file = File(root, relative).canonicalFile
        if (!file.absolutePath.startsWith(root.canonicalFile.absolutePath)) {
            return Payload(403, "application/json", "{\"error\":\"outside workspace\"}".toByteArray())
        }
        file.parentFile?.mkdirs()
        file.writeBytes(body)
        return json(JSONObject().put("ok", true).put("size", body.size))
    }

    private fun exec(params: Map<String, String>): Payload {
        val command = params["cmd"] ?: return Payload(400, "text/plain", "missing cmd".toByteArray())
        val result = runCatching {
            val process = ProcessBuilder("/system/bin/sh", "-c", command)
                .directory(root)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val finished = process.waitFor(20, java.util.concurrent.TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
            }
            output
        }.getOrElse { "sh: " + (it.message ?: "failed") + "\n" }
        return Payload(200, "text/plain; charset=utf-8", result.toByteArray())
    }

    private fun readBody(input: InputStream, length: Int): ByteArray {
        val buffer = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val count = input.read(buffer, offset, length - offset)
            if (count <= 0) {
                break
            }
            offset += count
        }
        return if (offset == length) buffer else buffer.copyOf(offset)
    }

    private fun readLine(input: InputStream): String? {
        val builder = StringBuilder()
        while (true) {
            val value = input.read()
            if (value < 0) {
                return if (builder.isEmpty()) null else builder.toString()
            }
            if (value == '\n'.code) {
                return builder.toString().trimEnd('\r')
            }
            builder.append(value.toChar())
        }
    }

    private fun parseQuery(query: String?): Map<String, String> {
        if (query.isNullOrEmpty()) {
            return emptyMap()
        }
        val result = LinkedHashMap<String, String>()
        for (pair in query.split("&")) {
            if (pair.isEmpty()) {
                continue
            }
            val index = pair.indexOf('=')
            val key = if (index < 0) pair else pair.substring(0, index)
            val value = if (index < 0) "" else pair.substring(index + 1)
            result[URLDecoder.decode(key, "UTF-8")] = URLDecoder.decode(value, "UTF-8")
        }
        return result
    }

    private fun json(body: JSONObject): Payload {
        return Payload(200, "application/json", body.toString().toByteArray())
    }

    private class Payload(val status: Int, val mime: String, val body: ByteArray)
}