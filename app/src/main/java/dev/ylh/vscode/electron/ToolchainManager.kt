package dev.ylh.vscode.electron

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

class ToolchainManager(private val context: Context) {

    private val root = File(context.filesDir, "extensions")

    fun list(): JSONArray {
        val result = JSONArray()
        for (directory in directories()) {
            val manifest = manifestOf(directory) ?: continue
            result.put(
                JSONObject()
                    .put("id", manifest.optString("id"))
                    .put("name", manifest.optString("name"))
                    .put("version", manifest.optString("version"))
                    .put("languages", manifest.optJSONArray("languages") ?: JSONArray())
            )
        }
        return result
    }

    fun toolchainFor(language: String): Toolchain? {
        for (directory in directories()) {
            val manifest = manifestOf(directory) ?: continue
            val languages = manifest.optJSONArray("languages") ?: continue
            var match = false
            for (index in 0 until languages.length()) {
                if (languages.optString(index) == language) {
                    match = true
                }
            }
            if (!match) {
                continue
            }
            val toolchain = Toolchain(directory, manifest)
            if (toolchain.binary("gopls") != null || toolchain.binary("rust-analyzer") != null || toolchain.binary("clangd") != null) {
                return toolchain
            }
        }
        return null
    }

    fun install(source: InputStream): JSONObject {
        val staging = File(context.cacheDir, "extension-staging")
        staging.deleteRecursively()
        staging.mkdirs()
        extract(source, staging)
        val manifest = manifestOf(staging)
            ?: return JSONObject().put("ok", false).put("error", "manifest.json is missing")
        val id = manifest.optString("id")
        if (id.isEmpty() || !id.matches(Regex("[a-z0-9-]+"))) {
            return JSONObject().put("ok", false).put("error", "invalid extension id")
        }
        val target = File(root, id)
        target.deleteRecursively()
        root.mkdirs()
        if (!staging.renameTo(target)) {
            staging.copyRecursively(target, overwrite = true)
            staging.deleteRecursively()
        }
        makeExecutable(target)
        return JSONObject()
            .put("ok", true)
            .put("id", id)
            .put("name", manifest.optString("name"))
            .put("version", manifest.optString("version"))
    }

    fun remove(id: String): Boolean {
        val target = File(root, id)
        if (!target.exists()) {
            return false
        }
        return target.deleteRecursively()
    }

    private fun directories(): List<File> {
        root.mkdirs()
        return root.listFiles()?.filter { it.isDirectory } ?: emptyList()
    }

    private fun manifestOf(directory: File): JSONObject? {
        val file = File(directory, "manifest.json")
        if (!file.exists()) {
            return null
        }
        return runCatching { JSONObject(file.readText()) }.getOrNull()
    }

    private fun extract(source: InputStream, target: File) {
        ZipInputStream(source.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val file = File(target, entry.name)
                if (!file.canonicalPath.startsWith(target.canonicalPath)) {
                    zip.closeEntry()
                    continue
                }
                if (entry.isDirectory) {
                    file.mkdirs()
                } else {
                    file.parentFile?.mkdirs()
                    file.outputStream().use { output -> zip.copyTo(output) }
                }
                zip.closeEntry()
            }
        }
    }

    private fun makeExecutable(directory: File) {
        val pending = ArrayDeque<File>()
        pending.add(directory)
        while (pending.isNotEmpty()) {
            val current = pending.removeFirst()
            val children = current.listFiles() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    pending.add(child)
                } else if (!child.name.contains('.')) {
                    child.setExecutable(true)
                }
            }
        }
        val bin = File(directory, "bin")
        val entries = bin.listFiles() ?: return
        for (entry in entries) {
            entry.setExecutable(true)
        }
    }
}

class Toolchain(private val root: File, private val manifest: JSONObject) {

    private val binaries = manifest.optJSONObject("binaries")

    fun binary(name: String): File? {
        val relative = binaries?.optString(name) ?: return null
        val file = File(root, relative)
        if (!file.exists()) {
            return null
        }
        file.setExecutable(true)
        return file
    }

    fun binDirectory(): File? {
        val directory = File(root, "bin")
        return if (directory.isDirectory) directory else null
    }

    fun sysroot(): File? {
        val relative = manifest.optString("sysroot")
        if (relative.isEmpty()) {
            return null
        }
        val directory = File(root, relative)
        return if (directory.isDirectory) directory else null
    }

    fun goroot(): File? {
        val relative = manifest.optString("goroot")
        if (relative.isEmpty()) {
            return null
        }
        val directory = File(root, relative)
        return if (directory.isDirectory) directory else null
    }
}
