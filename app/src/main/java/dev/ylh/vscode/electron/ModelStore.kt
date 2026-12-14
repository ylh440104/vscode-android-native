package dev.ylh.vscode.electron

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.util.UUID

object ModelStore {

    private const val FILE_NAME = "ai-models.json"

    private fun storeFile(root: File) = File(root.parentFile ?: root, FILE_NAME)

    private val defaultEndpoints = mapOf(
        "OPENAI" to "https://api.openai.com",
        "OPENAI_GENERIC" to "https://api.openai.com",
        "OPENAI_RESPONSES" to "https://api.openai.com",
        "OPENAI_RESPONSES_GENERIC" to "https://api.openai.com/v1",
        "OPENAI_CODEX" to "https://chatgpt.com/backend-api/codex",
        "DEEPSEEK" to "https://api.deepseek.com",
        "MOONSHOT" to "https://api.moonshot.cn/v1",
        "ZHIPU" to "https://open.bigmodel.cn/api/paas/v4",
        "ALIYUN" to "https://dashscope.aliyuncs.com/compatible-mode/v1",
        "SILICONFLOW" to "https://api.siliconflow.cn/v1",
        "OPENROUTER" to "https://openrouter.ai/api/v1",
        "MISTRAL" to "https://api.mistral.ai/v1",
        "XAI" to "https://api.x.ai/v1",
        "NVIDIA" to "https://integrate.api.nvidia.com/v1",
        "MINIMAX" to "https://api.minimax.chat/v1",
        "DOUBAO" to "https://ark.cn-beijing.volces.com/api/v3",
        "LMSTUDIO" to "http://127.0.0.1:1234/v1",
        "OLLAMA" to "http://127.0.0.1:11434/v1",
        "ANTHROPIC" to "https://api.anthropic.com",
        "ANTHROPIC_GENERIC" to "https://api.anthropic.com",
        "GOOGLE" to "https://generativelanguage.googleapis.com/v1beta",
        "GEMINI_GENERIC" to "https://generativelanguage.googleapis.com/v1beta"
    )

    private val anthropicTypes = setOf("ANTHROPIC", "ANTHROPIC_GENERIC")
    private val geminiTypes = setOf("GOOGLE", "GEMINI_GENERIC")
    private val responsesTypes = setOf("OPENAI_RESPONSES", "OPENAI_RESPONSES_GENERIC", "OPENAI_CODEX")

    fun family(provider: JSONObject): String {
        val type = provider.optString("type").uppercase()
        return when {
            type in anthropicTypes -> "anthropic"
            type in geminiTypes -> "gemini"
            type in responsesTypes -> "responses"
            else -> "openai"
        }
    }

    fun defaultEndpoint(type: String): String = defaultEndpoints[type.uppercase()] ?: ""

    fun completeEndpoint(type: String, endpoint: String, model: String): String {
        val trimmed = endpoint.trim()
        if (trimmed.isEmpty()) {
            return trimmed
        }
        if (trimmed.endsWith("#")) {
            return trimmed.removeSuffix("#")
        }
        val withoutSlash = trimmed.removeSuffix("/")
        val family = family(JSONObject().put("type", type))
        val path = runCatching { URL(trimmed).path.removeSuffix("/") }.getOrDefault("")
        return when (family) {
            "anthropic" -> when {
                path.isEmpty() -> withoutSlash + "/v1/messages"
                path.endsWith("/anthropic", ignoreCase = true) -> withoutSlash + "/v1/messages"
                path.endsWith("/v1", ignoreCase = true) -> withoutSlash + "/messages"
                else -> endpoint
            }
            "gemini" -> when {
                path.isEmpty() -> withoutSlash + "/models/" + model + ":generateContent"
                path.contains(":generateContent") -> endpoint
                else -> withoutSlash + "/models/" + model + ":generateContent"
            }
            "responses" -> when {
                path.isEmpty() -> withoutSlash + "/v1/responses"
                path.endsWith("/v1", ignoreCase = true) -> withoutSlash + "/responses"
                else -> endpoint
            }
            else -> when {
                path.isEmpty() -> withoutSlash + "/v1/chat/completions"
                path.endsWith("/v1", ignoreCase = true) -> withoutSlash + "/chat/completions"
                else -> endpoint
            }
        }
    }

    fun emptyStore(): JSONObject = JSONObject().put("activeId", "").put("providers", JSONArray())

    fun load(root: File): JSONObject {
        val file = storeFile(root)
        val store = runCatching { JSONObject(file.readText()) }.getOrElse { emptyStore() }
        if (!store.has("providers")) {
            store.put("providers", JSONArray())
        }
        migrateLegacy(root, store)
        return store
    }

    fun save(root: File, store: JSONObject) {
        storeFile(root).writeText(store.toString())
    }

    private fun migrateLegacy(root: File, store: JSONObject) {
        val providers = store.optJSONArray("providers") ?: JSONArray()
        if (providers.length() > 0) {
            return
        }
        val legacy = File(root.parentFile ?: root, "ai.json")
        if (!legacy.isFile) {
            return
        }
        val old = runCatching { JSONObject(legacy.readText()) }.getOrNull() ?: return
        val endpoint = old.optString("baseUrl")
        if (endpoint.isBlank() && old.optString("key").isBlank()) {
            return
        }
        val type = when (old.optString("provider").lowercase()) {
            "anthropic" -> "ANTHROPIC"
            else -> "OPENAI_GENERIC"
        }
        val provider = JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("name", if (type == "ANTHROPIC") "Anthropic" else "OpenAI 兼容")
            .put("type", type)
            .put("apiEndpoint", endpoint)
            .put("modelName", old.optString("model"))
            .put("useMultipleApiKeys", false)
            .put("keyPool", JSONArray().apply {
                val key = old.optString("key")
                if (key.isNotBlank()) {
                    put(
                        JSONObject()
                            .put("id", UUID.randomUUID().toString())
                            .put("key", key)
                            .put("name", "默认")
                            .put("isEnabled", true)
                            .put("availabilityStatus", "UNTESTED")
                            .put("usageCount", 0)
                            .put("lastUsed", 0)
                            .put("errorCount", 0)
                    )
                }
            })
            .put("currentKeyIndex", 0)
            .put("keyRotationMode", "ROUND_ROBIN")
            .put("customHeaders", JSONObject())
            .put("parameters", defaultParameters())
            .put("enableToolCall", true)
        providers.put(normalize(provider))
        store.put("providers", providers)
        store.put("activeId", provider.optString("id"))
        save(root, store)
    }

    fun defaultParameters(): JSONObject = JSONObject()
        .put("maxTokens", 4096)
        .put("temperature", 1.0)
        .put("topP", 1.0)
        .put("topK", 0)
        .put("presencePenalty", 0.0)
        .put("frequencyPenalty", 0.0)
        .put("repetitionPenalty", 1.0)

    fun normalize(input: JSONObject): JSONObject {
        val provider = JSONObject(input.toString())
        if (provider.optString("id").isBlank()) {
            provider.put("id", UUID.randomUUID().toString())
        }
        if (provider.optString("type").isBlank()) {
            provider.put("type", "OPENAI_GENERIC")
        }
        if (provider.optString("name").isBlank()) {
            provider.put("name", provider.optString("type"))
        }
        if (provider.optString("apiEndpoint").isBlank()) {
            provider.put("apiEndpoint", defaultEndpoint(provider.optString("type")))
        }
        if (!provider.has("keyPool")) {
            provider.put("keyPool", JSONArray())
        }
        if (!provider.has("customHeaders")) {
            provider.put("customHeaders", JSONObject())
        }
        if (!provider.has("parameters")) {
            provider.put("parameters", defaultParameters())
        }
        if (!provider.has("keyRotationMode")) {
            provider.put("keyRotationMode", "ROUND_ROBIN")
        }
        if (!provider.has("useMultipleApiKeys")) {
            provider.put("useMultipleApiKeys", false)
        }
        if (!provider.has("enableToolCall")) {
            provider.put("enableToolCall", true)
        }
        val pool = provider.optJSONArray("keyPool") ?: JSONArray()
        for (index in 0 until pool.length()) {
            val key = pool.optJSONObject(index) ?: continue
            if (key.optString("id").isBlank()) {
                key.put("id", UUID.randomUUID().toString())
            }
            if (!key.has("isEnabled")) {
                key.put("isEnabled", true)
            }
            if (!key.has("availabilityStatus")) {
                key.put("availabilityStatus", "UNTESTED")
            }
            if (!key.has("usageCount")) {
                key.put("usageCount", 0)
            }
            if (!key.has("lastUsed")) {
                key.put("lastUsed", 0)
            }
            if (!key.has("errorCount")) {
                key.put("errorCount", 0)
            }
        }
        return provider
    }

    fun providers(store: JSONObject): JSONArray = store.optJSONArray("providers") ?: JSONArray()

    fun find(store: JSONObject, id: String): JSONObject? {
        val array = providers(store)
        for (index in 0 until array.length()) {
            val provider = array.optJSONObject(index) ?: continue
            if (provider.optString("id") == id) {
                return provider
            }
        }
        return null
    }

    fun active(root: File): JSONObject? {
        val store = load(root)
        val activeId = store.optString("activeId")
        val found = find(store, activeId)
        if (found != null) {
            return found
        }
        val array = providers(store)
        return if (array.length() > 0) array.optJSONObject(0) else null
    }

    fun upsert(root: File, input: JSONObject): JSONObject {
        val store = load(root)
        val provider = normalize(input)
        val array = providers(store)
        var replaced = false
        for (index in 0 until array.length()) {
            val existing = array.optJSONObject(index) ?: continue
            if (existing.optString("id") == provider.optString("id")) {
                array.put(index, provider)
                replaced = true
                break
            }
        }
        if (!replaced) {
            array.put(provider)
        }
        store.put("providers", array)
        if (store.optString("activeId").isBlank()) {
            store.put("activeId", provider.optString("id"))
        }
        save(root, store)
        return provider
    }

    fun remove(root: File, id: String): Boolean {
        val store = load(root)
        val array = providers(store)
        val next = JSONArray()
        for (index in 0 until array.length()) {
            val provider = array.optJSONObject(index) ?: continue
            if (provider.optString("id") != id) {
                next.put(provider)
            }
        }
        store.put("providers", next)
        if (store.optString("activeId") == id) {
            store.put("activeId", if (next.length() > 0) next.optJSONObject(0)?.optString("id") ?: "" else "")
        }
        save(root, store)
        return next.length() != array.length()
    }

    fun activate(root: File, id: String): Boolean {
        val store = load(root)
        if (find(store, id) == null) {
            return false
        }
        store.put("activeId", id)
        save(root, store)
        return true
    }

    fun importText(root: File, text: String): JSONObject {
        val trimmed = text.trim()
        val array = when {
            trimmed.startsWith("[") -> runCatching { JSONArray(trimmed) }.getOrElse { JSONArray() }
            trimmed.startsWith("{") -> {
                val single = runCatching { JSONObject(trimmed) }.getOrElse { JSONObject() }
                when {
                    single.has("providers") -> single.optJSONArray("providers") ?: JSONArray()
                    else -> JSONArray().put(single)
                }
            }
            else -> JSONArray()
        }
        var count = 0
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            upsert(root, item)
            count += 1
        }
        return JSONObject().put("ok", count > 0).put("imported", count)
    }

    fun endpointFor(provider: JSONObject): String {
        val type = provider.optString("type")
        val model = firstModel(provider)
        return completeEndpoint(type, provider.optString("apiEndpoint"), model)
    }

    fun firstModel(provider: JSONObject): String {
        val name = provider.optString("modelName")
        return name.split(",").map { it.trim() }.filter { it.isNotEmpty() }.firstOrNull() ?: name.trim()
    }

    fun pickKey(provider: JSONObject): Pair<String, Int>? {
        val pool = provider.optJSONArray("keyPool") ?: JSONArray()
        val enabled = ArrayList<Pair<Int, JSONObject>>()
        var marked = false
        for (index in 0 until pool.length()) {
            val entry = pool.optJSONObject(index) ?: continue
            if (!entry.optBoolean("isEnabled", true)) {
                continue
            }
            val status = entry.optString("availabilityStatus")
            if (status.isNotEmpty() && status != "UNTESTED") {
                marked = true
            }
            enabled.add(index to entry)
        }
        if (enabled.isEmpty()) {
            val single = provider.optString("apiKey")
            return if (single.isNotBlank()) single to -1 else null
        }
        val candidates = if (marked) {
            enabled.filter { it.second.optString("availabilityStatus") == "AVAILABLE" }
        } else {
            enabled
        }
        if (candidates.isEmpty()) {
            return null
        }
        val selected = if (provider.optString("keyRotationMode") == "RANDOM") {
            candidates.random()
        } else {
            val start = provider.optInt("currentKeyIndex", 0).coerceAtLeast(0) % candidates.size
            candidates[start]
        }
        return selected.second.optString("key") to selected.first
    }

    fun markKeyUsed(root: File, providerId: String, keyIndex: Int, success: Boolean) {
        val store = load(root)
        val provider = find(store, providerId) ?: return
        val pool = provider.optJSONArray("keyPool") ?: return
        if (keyIndex < 0) {
            return
        }
        val entry = pool.optJSONObject(keyIndex) ?: return
        entry.put("usageCount", entry.optLong("usageCount", 0) + 1)
        entry.put("lastUsed", System.currentTimeMillis())
        if (success) {
            entry.put("errorCount", 0)
        } else {
            val errors = entry.optLong("errorCount", 0) + 1
            entry.put("errorCount", errors)
            if (errors >= 3) {
                entry.put("availabilityStatus", "UNAVAILABLE")
            }
        }
        val candidates = ArrayList<Int>()
        for (index in 0 until pool.length()) {
            val item = pool.optJSONObject(index) ?: continue
            if (item.optBoolean("isEnabled", true)) {
                candidates.add(index)
            }
        }
        val position = candidates.indexOf(keyIndex)
        if (position >= 0 && candidates.isNotEmpty()) {
            provider.put("currentKeyIndex", (position + 1) % candidates.size)
        }
        save(root, store)
    }
}