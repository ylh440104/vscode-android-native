package dev.ylh.vscode.electron

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object AiClient {

    private fun configFile(root: File) = File(root.parentFile ?: root, "ai.json")

    fun loadConfig(root: File): JSONObject {
        val file = configFile(root)
        return runCatching { JSONObject(file.readText()) }.getOrElse { JSONObject() }
    }

    fun saveConfig(root: File, body: JSONObject): JSONObject {
        val merged = loadConfig(root)
        for (name in listOf("baseUrl", "key", "model", "maxTokens")) {
            if (body.has(name)) {
                merged.put(name, body.get(name))
            }
        }
        configFile(root).writeText(merged.toString())
        return merged
    }

    fun chat(root: File, messages: JSONArray, maxTokens: Int): JSONObject {
        val config = loadConfig(root)
        val baseUrl = config.optString("baseUrl").ifBlank { "https://api.openai.com/v1" }.trimEnd('/')
        val url = if (baseUrl.endsWith("/chat/completions")) baseUrl else baseUrl + "/chat/completions"
        val payload = JSONObject()
            .put("model", config.optString("model").ifBlank { "gpt-4o-mini" })
            .put("messages", messages)
            .put("stream", false)
            .put("max_tokens", if (maxTokens > 0) maxTokens else config.optInt("maxTokens", 1024))
        val connection = (URL(url).openConnection() as HttpURLConnection)
        connection.requestMethod = "POST"
        connection.connectTimeout = 30000
        connection.readTimeout = 180000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        val key = config.optString("key")
        if (key.isNotBlank()) {
            connection.setRequestProperty("Authorization", "Bearer " + key)
        }
        runCatching {
            connection.outputStream.use { it.write(payload.toString().toByteArray()) }
        }
        val code = runCatching { connection.responseCode }.getOrElse { return JSONObject().put("ok", false).put("error", it.message ?: "network error") }
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) {
            return JSONObject().put("ok", false).put("status", code).put("error", text.take(600))
        }
        val parsed = runCatching { JSONObject(text) }.getOrNull()
            ?: return JSONObject().put("ok", false).put("error", "invalid response")
        val content = parsed.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            ?: ""
        return JSONObject().put("ok", true).put("content", content)
    }
}
