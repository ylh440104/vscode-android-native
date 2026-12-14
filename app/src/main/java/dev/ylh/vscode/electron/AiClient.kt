package dev.ylh.vscode.electron

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object AiClient {

    fun chat(root: File, messages: JSONArray, tools: JSONArray, maxTokens: Int, providerId: String): JSONObject {
        val store = ModelStore.load(root)
        val provider = if (providerId.isNotBlank()) {
            ModelStore.find(store, providerId) ?: ModelStore.active(root)
        } else {
            ModelStore.active(root)
        } ?: return failure("no model configured")
        val family = ModelStore.family(provider)
        val model = ModelStore.firstModel(provider)
        if (model.isBlank()) {
            return failure("model name is empty")
        }
        val pool = provider.optJSONArray("keyPool") ?: JSONArray()
        var attempts = 0
        for (index in 0 until pool.length()) {
            if (pool.optJSONObject(index)?.optBoolean("isEnabled", true) == true) {
                attempts += 1
            }
        }
        if (attempts == 0) {
            attempts = if (provider.optString("apiKey").isNotBlank()) 1 else 1
        }
        var lastError = failure("no api key")
        for (attempt in 0 until attempts) {
            val picked = ModelStore.pickKey(provider) ?: return failure("no available api key")
            val key = picked.first
            val keyIndex = picked.second
            val result = when (family) {
                "anthropic" -> requestAnthropic(provider, model, key, messages, tools, maxTokens)
                "gemini" -> requestGemini(provider, model, key, messages, tools, maxTokens)
                "responses" -> requestResponses(provider, model, key, messages, tools, maxTokens)
                else -> requestOpenAi(provider, model, key, messages, tools, maxTokens)
            }
            if (result.optBoolean("ok")) {
                ModelStore.markKeyUsed(root, provider.optString("id"), keyIndex, true)
                return result
            }
            ModelStore.markKeyUsed(root, provider.optString("id"), keyIndex, false)
            lastError = result
            if (result.optInt("status", 0) == 0) {
                break
            }
        }
        return lastError
    }

    private fun parameters(provider: JSONObject): JSONObject = provider.optJSONObject("parameters") ?: JSONObject()

    private fun effectiveMaxTokens(provider: JSONObject, maxTokens: Int): Int {
        if (maxTokens > 0) {
            return maxTokens
        }
        val value = parameters(provider).optInt("maxTokens", 0)
        return if (value > 0) value else 2048
    }

    private fun requestOpenAi(provider: JSONObject, model: String, key: String, messages: JSONArray, tools: JSONArray, maxTokens: Int): JSONObject {
        val url = ModelStore.endpointFor(provider)
        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("stream", false)
        payload.put("max_tokens", effectiveMaxTokens(provider, maxTokens))
        val params = parameters(provider)
        if (params.has("temperature")) {
            payload.put("temperature", params.optDouble("temperature", 1.0))
        }
        if (params.has("topP")) {
            payload.put("top_p", params.optDouble("topP", 1.0))
        }
        if (params.optDouble("presencePenalty", 0.0) != 0.0) {
            payload.put("presence_penalty", params.optDouble("presencePenalty", 0.0))
        }
        if (params.optDouble("frequencyPenalty", 0.0) != 0.0) {
            payload.put("frequency_penalty", params.optDouble("frequencyPenalty", 0.0))
        }
        if (tools.length() > 0 && provider.optBoolean("enableToolCall", true)) {
            payload.put("tools", tools)
            payload.put("tool_choice", "auto")
        }
        val headers = JSONObject().put("Authorization", "Bearer " + key)
        val result = post(url, payload.toString(), headers, provider)
        if (!result.getBoolean("ok")) {
            return result
        }
        val body = result.optJSONObject("body") ?: return failure("invalid response")
        val message = body.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            ?: return failure("missing choices")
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
        return JSONObject().put("ok", true).put("content", message.optString("content")).put("toolCalls", toolCalls)
    }

    private fun requestAnthropic(provider: JSONObject, model: String, key: String, messages: JSONArray, tools: JSONArray, maxTokens: Int): JSONObject {
        val url = ModelStore.endpointFor(provider)
        val system = StringBuilder()
        val converted = JSONArray()
        for (index in 0 until messages.length()) {
            val message = messages.getJSONObject(index)
            val role = message.optString("role")
            when (role) {
                "system" -> {
                    if (system.isNotEmpty()) {
                        system.append("\n")
                    }
                    system.append(message.optString("content"))
                }
                "tool" -> converted.put(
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
                else -> converted.put(JSONObject().put("role", role).put("content", message.optString("content")))
            }
        }
        val payload = JSONObject()
            .put("model", model)
            .put("max_tokens", effectiveMaxTokens(provider, maxTokens))
            .put("messages", converted)
        if (system.isNotEmpty()) {
            payload.put("system", system.toString())
        }
        val params = parameters(provider)
        if (params.has("temperature")) {
            payload.put("temperature", params.optDouble("temperature", 1.0))
        }
        if (params.has("topP")) {
            payload.put("top_p", params.optDouble("topP", 1.0))
        }
        if (tools.length() > 0 && provider.optBoolean("enableToolCall", true)) {
            val anthropicTools = JSONArray()
            for (index in 0 until tools.length()) {
                val function = tools.getJSONObject(index).optJSONObject("function") ?: continue
                anthropicTools.put(
                    JSONObject()
                        .put("name", function.optString("name"))
                        .put("description", function.optString("description"))
                        .put("input_schema", function.optJSONObject("parameters") ?: JSONObject().put("type", "object"))
                )
            }
            payload.put("tools", anthropicTools)
        }
        val headers = JSONObject()
            .put("x-api-key", key)
            .put("anthropic-version", "2023-06-01")
        val result = post(url, payload.toString(), headers, provider)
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

    private fun requestResponses(provider: JSONObject, model: String, key: String, messages: JSONArray, tools: JSONArray, maxTokens: Int): JSONObject {
        val url = ModelStore.endpointFor(provider)
        val input = JSONArray()
        val instructions = StringBuilder()
        for (index in 0 until messages.length()) {
            val message = messages.getJSONObject(index)
            val role = message.optString("role")
            when (role) {
                "system" -> {
                    if (instructions.isNotEmpty()) {
                        instructions.append("\n")
                    }
                    instructions.append(message.optString("content"))
                }
                "tool" -> input.put(
                    JSONObject()
                        .put("type", "function_call_output")
                        .put("call_id", message.optString("tool_call_id"))
                        .put("output", message.optString("content"))
                )
                "assistant" -> {
                    val content = message.optString("content")
                    if (content.isNotBlank()) {
                        input.put(
                            JSONObject()
                                .put("type", "message")
                                .put("role", "assistant")
                                .put("content", JSONArray().put(JSONObject().put("type", "output_text").put("text", content)))
                        )
                    }
                    message.optJSONArray("tool_calls")?.let { calls ->
                        for (callIndex in 0 until calls.length()) {
                            val call = calls.getJSONObject(callIndex)
                            val function = call.optJSONObject("function") ?: continue
                            input.put(
                                JSONObject()
                                    .put("type", "function_call")
                                    .put("call_id", call.optString("id"))
                                    .put("name", function.optString("name"))
                                    .put("arguments", function.optString("arguments"))
                            )
                        }
                    }
                }
                else -> input.put(
                    JSONObject()
                        .put("type", "message")
                        .put("role", "user")
                        .put("content", JSONArray().put(JSONObject().put("type", "input_text").put("text", message.optString("content"))))
                )
            }
        }
        val payload = JSONObject().put("model", model).put("input", input).put("stream", false)
        payload.put("max_output_tokens", effectiveMaxTokens(provider, maxTokens))
        if (instructions.isNotEmpty()) {
            payload.put("instructions", instructions.toString())
        }
        val params = parameters(provider)
        if (params.has("temperature")) {
            payload.put("temperature", params.optDouble("temperature", 1.0))
        }
        if (params.has("topP")) {
            payload.put("top_p", params.optDouble("topP", 1.0))
        }
        if (tools.length() > 0 && provider.optBoolean("enableToolCall", true)) {
            val responseTools = JSONArray()
            for (index in 0 until tools.length()) {
                val function = tools.getJSONObject(index).optJSONObject("function") ?: continue
                responseTools.put(
                    JSONObject()
                        .put("type", "function")
                        .put("name", function.optString("name"))
                        .put("description", function.optString("description"))
                        .put("parameters", function.optJSONObject("parameters") ?: JSONObject().put("type", "object"))
                )
            }
            payload.put("tools", responseTools)
        }
        val headers = JSONObject().put("Authorization", "Bearer " + key)
        val result = post(url, payload.toString(), headers, provider)
        if (!result.getBoolean("ok")) {
            return result
        }
        val body = result.optJSONObject("body") ?: return failure("invalid response")
        val output = body.optJSONArray("output") ?: return failure("missing output")
        val text = StringBuilder()
        val toolCalls = JSONArray()
        for (index in 0 until output.length()) {
            val item = output.getJSONObject(index)
            when (item.optString("type")) {
                "message" -> {
                    val content = item.optJSONArray("content") ?: continue
                    for (partIndex in 0 until content.length()) {
                        val part = content.getJSONObject(partIndex)
                        if (part.optString("type") == "output_text") {
                            text.append(part.optString("text"))
                        }
                    }
                }
                "function_call" -> toolCalls.put(
                    JSONObject()
                        .put("id", item.optString("call_id"))
                        .put("name", item.optString("name"))
                        .put("arguments", item.optString("arguments"))
                )
            }
        }
        return JSONObject().put("ok", true).put("content", text.toString()).put("toolCalls", toolCalls)
    }

    private fun requestGemini(provider: JSONObject, model: String, key: String, messages: JSONArray, tools: JSONArray, maxTokens: Int): JSONObject {
        val endpoint = ModelStore.endpointFor(provider)
        val url = endpoint + (if (endpoint.contains("?")) "&" else "?") + "key=" + key
        val contents = JSONArray()
        val system = StringBuilder()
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
                contents.put(
                    JSONObject()
                        .put("role", "user")
                        .put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put(
                                    "functionResponse",
                                    JSONObject()
                                        .put("name", message.optString("tool_call_id"))
                                        .put("response", JSONObject().put("content", message.optString("content")))
                                )
                            )
                        )
                )
                continue
            }
            contents.put(
                JSONObject()
                    .put("role", if (role == "assistant") "model" else "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", message.optString("content"))))
            )
        }
        val payload = JSONObject().put("contents", contents)
        if (system.isNotEmpty()) {
            payload.put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system.toString()))))
        }
        val generation = JSONObject().put("maxOutputTokens", effectiveMaxTokens(provider, maxTokens))
        val params = parameters(provider)
        if (params.has("temperature")) {
            generation.put("temperature", params.optDouble("temperature", 1.0))
        }
        if (params.has("topP")) {
            generation.put("topP", params.optDouble("topP", 1.0))
        }
        payload.put("generationConfig", generation)
        if (tools.length() > 0 && provider.optBoolean("enableToolCall", true)) {
            val declarations = JSONArray()
            for (index in 0 until tools.length()) {
                val function = tools.getJSONObject(index).optJSONObject("function") ?: continue
                declarations.put(
                    JSONObject()
                        .put("name", function.optString("name"))
                        .put("description", function.optString("description"))
                        .put("parameters", function.optJSONObject("parameters") ?: JSONObject().put("type", "object"))
                )
            }
            payload.put("tools", JSONArray().put(JSONObject().put("functionDeclarations", declarations)))
        }
        val result = post(url, payload.toString(), JSONObject(), provider)
        if (!result.getBoolean("ok")) {
            return result
        }
        val body = result.optJSONObject("body") ?: return failure("invalid response")
        val parts = body.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            ?: return failure("missing candidates")
        val text = StringBuilder()
        val toolCalls = JSONArray()
        for (index in 0 until parts.length()) {
            val part = parts.getJSONObject(index)
            if (part.has("text")) {
                text.append(part.optString("text"))
            }
            val call = part.optJSONObject("functionCall")
            if (call != null) {
                toolCalls.put(
                    JSONObject()
                        .put("id", "call_" + index)
                        .put("name", call.optString("name"))
                        .put("arguments", (call.optJSONObject("args") ?: JSONObject()).toString())
                )
            }
        }
        return JSONObject().put("ok", true).put("content", text.toString()).put("toolCalls", toolCalls)
    }

    private fun post(url: String, bodyText: String, headers: JSONObject, provider: JSONObject): JSONObject {
        val connection = runCatching { URL(url).openConnection() as HttpURLConnection }
            .getOrElse { return failure("bad url: " + (it.message ?: url)) }
        return runCatching {
            connection.requestMethod = "POST"
            connection.connectTimeout = 30000
            connection.readTimeout = 180000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "vscode-android/1.0")
            for (name in headers.keys()) {
                connection.setRequestProperty(name, headers.optString(name))
            }
            val custom = provider.optJSONObject("customHeaders") ?: JSONObject()
            for (name in custom.keys()) {
                connection.setRequestProperty(name, custom.optString(name))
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