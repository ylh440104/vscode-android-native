package dev.ylh.vscode.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.io.File

class ExtensionsController(private val directory: File) {

    var query by mutableStateOf("")

    var results by mutableStateOf<List<MarketplaceExtension>>(emptyList())

    var installed by mutableStateOf<List<InstalledExtension>>(emptyList())

    var loading by mutableStateOf(false)

    var installing by mutableStateOf<String?>(null)

    var error by mutableStateOf<String?>(null)

    init {
        directory.mkdirs()
        loadInstalled()
    }

    suspend fun search(text: String) {
        query = text
        loading = true
        error = null
        runCatching { Marketplace.search(text) }
            .onSuccess { results = it }
            .onFailure {
                results = emptyList()
                error = it.message ?: "Marketplace search failed"
            }
        loading = false
    }

    suspend fun install(extension: MarketplaceExtension) {
        installing = extension.id
        error = null
        val target = File(directory, extension.id + "-" + extension.version)
        val ok = runCatching { Marketplace.install(extension, target) }.getOrDefault(false)
        if (ok) {
            loadInstalled()
        } else {
            error = "Could not install " + extension.displayName
        }
        installing = null
    }

    fun uninstall(extension: InstalledExtension) {
        val target = File(directory, extension.id + "-" + extension.version)
        target.deleteRecursively()
        loadInstalled()
    }

    fun isInstalled(id: String): Boolean = installed.any { it.id == id }

    private fun loadInstalled() {
        val found = ArrayList<InstalledExtension>()
        directory.listFiles()?.forEach { child ->
            if (!child.isDirectory) {
                return@forEach
            }
            val metaFile = File(child, ".installed.json")
            if (!metaFile.exists()) {
                return@forEach
            }
            runCatching {
                val meta = JSONObject(metaFile.readText())
                InstalledExtension(
                    id = meta.optString("id"),
                    displayName = meta.optString("displayName"),
                    publisher = meta.optString("publisher"),
                    version = meta.optString("version")
                )
            }.getOrNull()?.let { found.add(it) }
        }
        installed = found.sortedBy { it.displayName.lowercase() }
    }
}
