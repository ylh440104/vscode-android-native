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
        for (name in listOf("baseUrl", "key", "model", "maxTokens", "provider")) {
            if (body.has(name)) {
                merged.put(name, body.get(name))
            }
        }
        configFile(root).writeText(merged.toString())
        return merged
    }

    fun chat(root: File, messages: JSONArray, tools: JSONArray, maxTokens: Int): JSONObject {
        val config = loadConfig(root)
        val provider = config.optString("provider").ifBlank { "openai" }
        return if (provider == "anthropic") {
            chatAnthropic(config, messages, tools, maxTokens)
        } else {
            chatOpenAi(config, messages, tools, maxTokens)
        }
    }

    private fun chatOpenAi(config: JSONObject, messages: JSONArray, tools: JSONArray, maxTokens: Int): JSONObject {
        val baseUrl = config.optString("baseUrl").ifBlank { "https://api.openai.com/v1" }.trimEnd('/')
        val url = if (baseUrl.endsWith("/chat/completions")) baseUrl else baseUrl + "/chat/completions"
        val payload = JSONObject()
            .put("model", config.optString("model").ifBlank { "gpt-4o-mini" })
            .put("messages", messages)
            .put("stream", false)
            .put("max_tokens", if (maxTokens > 0) maxTokens else config.optInt("maxTokens", 1200))
        if (tools.length() > 0) {
            payload.put("tools", tools)
            payload.put("tool_choice", "auto")
        }
        val result = post(url, payload.toString(), config.optString("key"), null)
        if (!result.getBoolean("ok")) {
            return result
        }
        val body = result.optJSONObject("body") ?: return failure("invalid response")
        val message = body.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            ?: return failure("missing choices")
        val content = message.optString("content")
        val toolCalls = JSONArray()
        message.optJSONArray("tool_calls")?.let { calls ->
            for (index in 0 until calls.length()) {
                val call = calls.getJSONObject(index)
                val function = call.optJSONObject("function") ?: continue
                toolCalls.put(
                    JSONObject()
                        .put("id", call.optString("id"))
                        .put("name", function.optString("name"))
                        .put("arguments", function.optString("arguments"))
                )
            }
        }
        return JSONObject().put("ok", true).put("content", content).put("toolCalls", toolCalls)
    }

    private fun chatAnthropic(config: JSONObject, messages: JSONArray, tools: JSONArray, maxTokens: Int): JSONObject {
        val baseUrl = config.optString("baseUrl").ifBlank { "https://api.anthropic.com/v1" }.trimEnd('/')
        val url = if (baseUrl.endsWith("/messages")) baseUrl else baseUrl + "/messages"
        val system = StringBuilder()
        val converted = JSONArray()
        for (index in 0 until messages.length()) {
            val message = messages.getJSONObject(index)
            val role = message.optString("role")
            if (role == "system") {
                if (system.isNotEmpty()) {
                    system.append("\n")
                }
                system.append(message.optString("content"))
                continue
            }
            if (role == "tool") {
                converted.put(
                    JSONObject()
                        .put("role", "user")
                        .put(
                            "content",
                            JSONArray().put(
                                JSONObject()
                                    .put("type", "tool_result")
                                    .put("tool_use_id", message.optString("tool_call_id"))
                                    .put("content", message.optString("content"))
                            )
                        )
                )
                continue
            }
            converted.put(JSONObject().put("role", role).put("content", message.optString("content")))
        }
        val payload = JSONObject()
            .put("model", config.optString("model").ifBlank { "claude-3-5-sonnet-latest" })
            .put("max_tokens", if (maxTokens > 0) maxTokens else config.optInt("maxTokens", 1200))
            .put("messages", converted)
        if (system.isNotEmpty()) {
            payload.put("system", system.toString())
        }
        if (tools.length() > 0) {
            val anthropicTools = JSONArray()
            for (index in 0 until tools.length()) {
                val tool = tools.getJSONObject(index)
                val function = tool.optJSONObject("function") ?: continue
                anthropicTools.put(
                    JSONObject()
                        .put("name", function.optString("name"))
                        .put("description", function.optString("description"))
                        .put("input_schema", function.optJSONObject("parameters") ?: JSONObject())
                )
            }
            payload.put("tools", anthropicTools)
        }
        val result = post(url, payload.toString(), null, config.optString("key"))
        if (!result.getBoolean("ok")) {
            return result
        }
        val body = result.optJSONObject("body") ?: return failure("invalid response")
        val blocks = body.optJSONArray("content") ?: return failure("missing content")
        val text = StringBuilder()
        val toolCalls = JSONArray()
        for (index in 0 until blocks.length()) {
            val block = blocks.getJSONObject(index)
            when (block.optString("type")) {
                "text" -> text.append(block.optString("text"))
                "tool_use" -> toolCalls.put(
                    JSONObject()
                        .put("id", block.optString("id"))
                        .put("name", block.optString("name"))
                        .put("arguments", (block.optJSONObject("input") ?: JSONObject()).toString())
                )
            }
        }
        return JSONObject().put("ok", true).put("content", text.toString()).put("toolCalls", toolCalls)
    }

    private fun post(url: String, bodyText: String, bearerKey: String?, apiKey: String?): JSONObject {
        val connection = runCatching { URL(url).openConnection() as HttpURLConnection }
            .getOrElse { return failure(it.message ?: "bad url") }
        return runCatching {
            connection.requestMethod = "POST"
            connection.connectTimeout = 30000
            connection.readTimeout = 180000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            if (!bearerKey.isNullOrBlank()) {
                connection.setRequestProperty("Authorization", "Bearer " + bearerKey)
            }
            if (!apiKey.isNullOrBlank()) {
                connection.setRequestProperty("x-api-key", apiKey)
                connection.setRequestProperty("anthropic-version", "2023-06-01")
            }
            connection.outputStream.use { it.write(bodyText.toByteArray()) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                return@runCatching JSONObject().put("ok", false).put("status", code).put("error", text.take(600))
            }
            val parsed = runCatching { JSONObject(text) }.getOrNull() ?: return@runCatching failure("invalid json")
            JSONObject().put("ok", true).put("body", parsed)
        }.getOrElse { failure(it.message ?: "request failed") }
    }

    private fun failure(message: String): JSONObject = JSONObject().put("ok", false).put("error", message)
}