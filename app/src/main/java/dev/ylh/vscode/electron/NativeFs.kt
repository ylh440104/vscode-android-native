package dev.ylh.vscode.electron

import android.util.Log
import dev.ylh.vscode.model.NativeGit
import android.webkit.WebResourceResponse
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URLDecoder
import java.util.Base64

class NativeFs(
    private val root: File,
    private val portProvider: () -> Int = { 0 },
    private val libraryDir: String = "",
    private val goroot: String = ""
) {

    private val languageService = LanguageService(root)

    init {
        if (!root.exists()) {
            root.mkdirs()
        }
    }

    fun handle(path: String, query: String?): WebResourceResponse {
        Log.i("NativeFs", path + "?" + (query ?: ""))
        val params = parseQuery(query)
        val result = runCatching {
            when (path) {
                "/native/fs/list" -> list(params)
                "/native/fs/stat" -> stat(params)
                "/native/fs/read" -> read(params)
                "/native/fs/write" -> write(params)
                "/native/fs/mkdir" -> mkdir(params)
                "/native/fs/delete" -> delete(params)
                "/native/fs/rename" -> rename(params)
                "/native/fs/roots" -> roots()
                "/native/config" -> json(
                    JSONObject()
                        .put("port", portProvider())
                        .put("root", root.absolutePath)
                        .put("libraryDir", libraryDir)
                        .put("goroot", File(root.parentFile, "goroot").absolutePath)
                )
                "/native/git/status" -> gitStatus()
                "/native/git/log" -> gitLog(params)
                "/native/git/init" -> gitInit()
                "/native/git/commit" -> gitCommit(params)
                "/native/git/push" -> gitPush(params)
                "/native/git/stage" -> gitStage(params)
                "/native/git/unstage" -> gitUnstage(params)
                "/native/git/discard" -> gitDiscard(params)
                "/native/git/branches" -> gitBranches()
                "/native/git/checkout" -> gitCheckout(params)
                "/native/git/diff" -> gitDiff(params)
                "/native/git/commit/files" -> gitCommitFiles(params)
                "/native/git/branch/create" -> gitBranchCreate(params)
                "/native/git/branch/delete" -> gitBranchDelete(params)
                "/native/git/merge" -> gitMerge(params)
                "/native/git/stash" -> gitStash(params)
                "/native/git/tags" -> gitTags()
                "/native/git/tag/create" -> gitTagCreate(params)
                "/native/git/remote" -> gitRemote(params)
                "/native/git/fetch" -> gitFetch(params)
                "/native/git/pull" -> gitPull(params)
                "/native/git/push-remote" -> gitPushRemote(params)
                "/native/fs/search" -> search(params)
                "/native/term/start" -> termStart()
                "/native/term/write" -> termWrite(params)
                "/native/term/read" -> termRead(params)
                "/native/term/stop" -> termStop(params)
                "/native/lang/complete" -> text(languageService.complete(params["path"] ?: "/", (params["line"] ?: "0").toIntOrNull() ?: 0, (params["column"] ?: "0").toIntOrNull() ?: 0))
                "/native/lang/hover" -> text(languageService.hover(params["path"] ?: "/", (params["line"] ?: "0").toIntOrNull() ?: 0, (params["column"] ?: "0").toIntOrNull() ?: 0))
                "/native/lang/symbols" -> text(languageService.symbols(params["path"] ?: "/"))
                "/native/lang/diagnostics" -> text(languageService.diagnostics(params["path"] ?: "/"))
                else -> json(JSONObject().put("error", "unknown endpoint"))
            }
        }
        return result.getOrElse { json(JSONObject().put("error", it.message ?: "native fs failure")) }
    }

    private fun roots(): WebResourceResponse {
        val node = JSONObject()
            .put("name", "workspace")
            .put("path", "/")
            .put("isDirectory", true)
        return json(JSONObject().put("root", node).put("absolute", root.absolutePath))
    }

    private fun list(params: Map<String, String>): WebResourceResponse {
        val directory = resolve(params["path"] ?: "/")
        if (!directory.isDirectory) {
            return json(JSONObject().put("error", "not a directory"))
        }
        val entries = JSONArray()
        directory.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))?.forEach { child ->
            entries.put(
                JSONObject()
                    .put("name", child.name)
                    .put("isDirectory", child.isDirectory)
                    .put("size", child.length())
                    .put("mtime", child.lastModified())
            )
        }
        return json(JSONObject().put("path", params["path"] ?: "/").put("entries", entries))
    }

    private fun stat(params: Map<String, String>): WebResourceResponse {
        val file = resolve(params["path"] ?: "/")
        return json(
            JSONObject()
                .put("name", file.name)
                .put("isDirectory", file.isDirectory)
                .put("size", file.length())
                .put("mtime", file.lastModified())
                .put("ctime", file.lastModified())
                .put("exists", file.exists())
        )
    }

    private fun read(params: Map<String, String>): WebResourceResponse {
        val file = resolve(params["path"] ?: "/")
        if (!file.exists() || file.isDirectory) {
            return response(404, "Not Found", "text/plain", ByteArrayInputStream(ByteArray(0)))
        }
        return response(200, "OK", "application/octet-stream", file.inputStream(), null)
    }

    private fun write(params: Map<String, String>): WebResourceResponse {
        val file = resolve(params["path"] ?: "")
        val data = params["data"] ?: ""
        val bytes = runCatching { Base64.getDecoder().decode(data) }.getOrElse { ByteArray(0) }
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        return json(JSONObject().put("ok", true).put("size", bytes.size))
    }

    private fun mkdir(params: Map<String, String>): WebResourceResponse {
        val file = resolve(params["path"] ?: "")
        file.mkdirs()
        return json(JSONObject().put("ok", true))
    }

    private fun delete(params: Map<String, String>): WebResourceResponse {
        val file = resolve(params["path"] ?: "")
        val removed = if (file.isDirectory) file.deleteRecursively() else file.delete()
        return json(JSONObject().put("ok", removed))
    }

    private fun rename(params: Map<String, String>): WebResourceResponse {
        val from = resolve(params["from"] ?: "")
        val to = resolve(params["to"] ?: "")
        to.parentFile?.mkdirs()
        return json(JSONObject().put("ok", from.renameTo(to)))
    }


    private fun gitCommitFiles(params: Map<String, String>): WebResourceResponse {
        return json(JSONObject().put("files", nativeGit().commitFiles(params["hash"] ?: "")))
    }

    private fun gitBranchCreate(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().createBranch(params["name"] ?: "", params["checkout"]?.toBooleanStrictOrNull() ?: false))
    }

    private fun gitBranchDelete(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().deleteBranch(params["name"] ?: ""))
    }

    private fun gitMerge(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().merge(params["name"] ?: "", params["message"] ?: ("Merge " + (params["name"] ?: ""))))
    }

    private fun gitStash(params: Map<String, String>): WebResourceResponse {
        return json(
            nativeGit().stash(
                params["action"] ?: "create",
                params["message"] ?: "WIP",
                params["index"]?.toIntOrNull() ?: 0
            )
        )
    }

    private fun gitTags(): WebResourceResponse {
        return json(JSONObject().put("tags", nativeGit().tags()))
    }

    private fun gitTagCreate(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().createTag(params["name"] ?: "", params["message"] ?: ""))
    }

    private fun termStart(): WebResourceResponse {
        val session = ShellSession.start(root)
        return json(JSONObject().put("session", session.id).put("cwd", root.absolutePath))
    }

    private fun termWrite(params: Map<String, String>): WebResourceResponse {
        val session = ShellSession.get(params["session"] ?: "")
            ?: return json(JSONObject().put("ok", false).put("error", "unknown session"))
        val ok = session.write(params["data"] ?: "")
        return json(JSONObject().put("ok", ok))
    }

    private fun termRead(params: Map<String, String>): WebResourceResponse {
        val session = ShellSession.get(params["session"] ?: "")
            ?: return json(JSONObject().put("ok", false).put("error", "unknown session"))
        val offset = params["offset"]?.toIntOrNull() ?: 0
        val (text, next) = session.read(offset)
        return json(JSONObject().put("ok", true).put("data", text).put("offset", next))
    }

    private fun termStop(params: Map<String, String>): WebResourceResponse {
        ShellSession.stop(params["session"] ?: "")
        return json(JSONObject().put("ok", true))
    }

    private fun gitRemote(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().setRemote(params["owner"] ?: "", params["repo"] ?: ""))
    }

    private fun gitFetch(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().fetch(params["token"] ?: ""))
    }

    private fun gitPull(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().pull(params["token"] ?: "", params["branch"] ?: ""))
    }

    private fun gitPushRemote(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().pushRemote(params["token"] ?: "", params["branch"] ?: ""))
    }

    private fun search(params: Map<String, String>): WebResourceResponse {
        val query = params["query"] ?: ""
        val matches = JSONArray()
        if (query.isEmpty()) {
            return json(JSONObject().put("matches", matches))
        }
        val useRegex = params["regex"]?.toBooleanStrictOrNull() ?: false
        val caseSensitive = params["case"]?.toBooleanStrictOrNull() ?: false
        val limit = params["limit"]?.toIntOrNull() ?: 300
        val base = resolve(params["path"] ?: "/")
        val pattern = if (useRegex) {
            runCatching { Regex(if (caseSensitive) query else "(?i)" + query) }.getOrNull()
        } else {
            null
        }
        val needle = if (caseSensitive) query else query.lowercase()
        val queue = ArrayDeque<File>()
        queue.add(base)
        var visited = 0
        while (queue.isNotEmpty() && matches.length() < limit && visited < 20000) {
            val current = queue.removeFirst()
            visited += 1
            val children = current.listFiles() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    val name = child.name
                    if (name == ".git" || name == "node_modules" || name == "build" || name == ".gradle") {
                        continue
                    }
                    queue.add(child)
                    continue
                }
                if (matches.length() >= limit) {
                    break
                }
                if (child.length() > 2_000_000L) {
                    continue
                }
                val relative = child.absolutePath.removePrefix(root.absolutePath).replace('\\', '/')
                val lines = runCatching { child.readLines() }.getOrNull() ?: continue
                for ((index, line) in lines.withIndex()) {
                    val hit = if (pattern != null) {
                        pattern.containsMatchIn(line)
                    } else {
                        (if (caseSensitive) line else line.lowercase()).contains(needle)
                    }
                    if (!hit) {
                        continue
                    }
                    val column = if (pattern != null) {
                        pattern.find(line)?.range?.first ?: 0
                    } else {
                        (if (caseSensitive) line else line.lowercase()).indexOf(needle)
                    }
                    matches.put(
                        JSONObject()
                            .put("path", if (relative.startsWith("/")) relative else "/" + relative)
                            .put("line", index)
                            .put("column", maxOf(column, 0))
                            .put("length", if (pattern != null) (pattern.find(line)?.value?.length ?: query.length) else query.length)
                            .put("text", if (line.length > 400) line.substring(0, 400) else line)
                    )
                    if (matches.length() >= limit) {
                        break
                    }
                }
            }
        }
        return json(JSONObject().put("matches", matches).put("limitHit", matches.length() >= limit))
    }

    private fun nativeGit(): NativeGit = NativeGit(root)

    private fun gitStatus(): WebResourceResponse {
        return json(nativeGit().status())
    }

    private fun gitLog(params: Map<String, String>): WebResourceResponse {
        val limit = params["limit"]?.toIntOrNull() ?: 50
        val skip = params["skip"]?.toIntOrNull() ?: 0
        return json(JSONObject().put("commits", nativeGit().log(limit, skip)))
    }

    private fun gitInit(): WebResourceResponse {
        val created = nativeGit().init()
        return json(JSONObject().put("ok", created).put("branch", nativeGit().headBranch()))
    }

    private fun gitCommit(params: Map<String, String>): WebResourceResponse {
        val message = params["message"] ?: "Update from VS Code for Android"
        val author = params["author"] ?: "android"
        val email = params["email"] ?: "android@localhost"
        return json(nativeGit().commit(message, author, email))
    }

    private fun gitPush(params: Map<String, String>): WebResourceResponse {
        val owner = params["owner"] ?: ""
        val repo = params["repo"] ?: ""
        val token = params["token"] ?: ""
        val branch = params["branch"] ?: "main"
        val message = params["message"] ?: "Update from VS Code for Android"
        if (owner.isEmpty() || repo.isEmpty() || token.isEmpty()) {
            return json(JSONObject().put("ok", false).put("error", "missing GitHub configuration"))
        }
        val result = runCatching { GitHubClient(token).push(root, owner, repo, branch, message) }
            .getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "push failed") }
        return json(result)
    }

    private fun gitStage(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().stage(params["path"] ?: ""))
    }

    private fun gitUnstage(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().unstage(params["path"] ?: ""))
    }

    private fun gitDiscard(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().discard(params["path"] ?: ""))
    }

    private fun gitBranches(): WebResourceResponse {
        return json(nativeGit().branches())
    }

    private fun gitCheckout(params: Map<String, String>): WebResourceResponse {
        return json(nativeGit().checkout(params["name"] ?: ""))
    }

    private fun gitDiff(params: Map<String, String>): WebResourceResponse {
        val body = nativeGit().diff(
            params["path"] ?: "",
            params["staged"]?.toBooleanStrictOrNull() ?: false,
            params["commit"] ?: ""
        )
        return text(body)
    }

    private fun resolve(path: String): File {
        val relative = path.trimStart('/')
        val candidate = File(root, relative).canonicalFile
        val rootPath = root.canonicalFile.absolutePath
        if (!candidate.absolutePath.startsWith(rootPath)) {
            throw IllegalArgumentException("path outside workspace")
        }
        return candidate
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

    private fun text(body: String): WebResourceResponse {
        return response(200, "OK", "application/json", ByteArrayInputStream(body.toByteArray()))
    }

    private fun json(body: JSONObject): WebResourceResponse {
        val bytes = body.toString().toByteArray()
        return response(200, "OK", "application/json", ByteArrayInputStream(bytes))
    }

    private fun response(
        status: Int,
        reason: String,
        mime: String,
        stream: java.io.InputStream,
        encoding: String? = "UTF-8"
    ): WebResourceResponse {
        val headers = HashMap<String, String>()
        headers["Access-Control-Allow-Origin"] = "*"
        headers["Cache-Control"] = "no-store"
        return WebResourceResponse(mime, encoding, status, reason, headers, stream)
    }
}