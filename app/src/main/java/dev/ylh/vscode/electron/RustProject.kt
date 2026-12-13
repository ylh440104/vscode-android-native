package dev.ylh.vscode.electron

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object RustProject {

    private val candidates = listOf("src/main.rs", "src/lib.rs", "main.rs", "lib.rs")

    fun ensure(workspace: File, sysroot: File) {
        val target = File(workspace, "rust-project.json")
        if (target.exists()) {
            return
        }
        val rootModule = candidates
            .map { File(workspace, it) }
            .firstOrNull { it.exists() }
            ?: return
        val crate = JSONObject()
            .put("root_module", rootModule.absolutePath)
            .put("edition", "2021")
            .put("deps", JSONArray())
            .put("cfg", JSONArray().put("unix"))
            .put("env", JSONObject().put("CARGO_PKG_NAME", "workspace").put("CARGO_PKG_VERSION", "0.1.0"))
        val project = JSONObject()
            .put("sysroot_src", sysroot.absolutePath)
            .put("crates", JSONArray().put(crate))
        target.writeText(project.toString(2))
    }
}
