package dev.ylh.vscode.electron

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

class GitHubClient(private val token: String) {

    private val api = "https://api.github.com"

    private class TreeNode {
        val files = LinkedHashMap<String, String>()
        val directories = LinkedHashMap<String, TreeNode>()
    }

    fun push(root: File, owner: String, repo: String, branch: String, message: String): JSONObject {
        val files = LinkedHashMap<String, File>()
        collect(root, "", files)
        val blobs = LinkedHashMap<String, String>()
        for ((path, file) in files) {
            val content = Base64.getEncoder().encodeToString(file.readBytes())
            val body = JSONObject().put("content", content).put("encoding", "base64")
            val response = request("POST", api + "/repos/" + owner + "/" + repo + "/git/blobs", body)
            blobs[path] = response.getString("sha")
        }
        val tree = TreeNode()
        for ((path, sha) in blobs) {
            val parts = path.split("/")
            var node = tree
            for (index in 0 until parts.size - 1) {
                node = node.directories.getOrPut(parts[index]) { TreeNode() }
            }
            node.files[parts.last()] = sha
        }
        val treeSha = writeTree(owner, repo, tree)
        val parents = JSONArray()
        val existing = runCatching {
            request("GET", api + "/repos/" + owner + "/" + repo + "/git/ref/heads/" + branch, null)
        }.getOrNull()
        if (existing != null) {
            parents.put(existing.getJSONObject("object").getString("sha"))
        }
        val commitBody = JSONObject()
            .put("message", message)
            .put("tree", treeSha)
            .put("parents", parents)
        val commit = request("POST", api + "/repos/" + owner + "/" + repo + "/git/commits", commitBody)
        val commitSha = commit.getString("sha")
        if (existing != null) {
            request(
                "PATCH",
                api + "/repos/" + owner + "/" + repo + "/git/refs/heads/" + branch,
                JSONObject().put("sha", commitSha).put("force", false)
            )
        } else {
            request(
                "POST",
                api + "/repos/" + owner + "/" + repo + "/git/refs",
                JSONObject().put("ref", "refs/heads/" + branch).put("sha", commitSha)
            )
        }
        return JSONObject().put("ok", true).put("commit", commitSha).put("branch", branch)
    }

    private fun writeTree(owner: String, repo: String, node: TreeNode): String {
        val entries = JSONArray()
        for ((name, sha) in node.files) {
            entries.put(JSONObject().put("path", name).put("mode", "100644").put("type", "blob").put("sha", sha))
        }
        for ((name, child) in node.directories) {
            val childSha = writeTree(owner, repo, child)
            entries.put(JSONObject().put("path", name).put("mode", "040000").put("type", "tree").put("sha", childSha))
        }
        val response = request(
            "POST",
            api + "/repos/" + owner + "/" + repo + "/git/trees",
            JSONObject().put("tree", entries)
        )
        return response.getString("sha")
    }

    private fun collect(directory: File, prefix: String, out: MutableMap<String, File>) {
        val children = directory.listFiles() ?: return
        for (child in children) {
            if (child.name == ".git") {
                continue
            }
            val path = if (prefix.isEmpty()) child.name else prefix + "/" + child.name
            if (child.isDirectory) {
                collect(child, path, out)
            } else if (child.length() < 20_000_000L) {
                out[path] = child
            }
        }
    }

    private fun request(method: String, url: String, body: JSONObject?): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 30000
        connection.setRequestProperty("Authorization", "Bearer " + token)
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "VSCode-Android")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        connection.disconnect()
        if (code !in 200..299) {
            throw IllegalStateException("GitHub " + code + ": " + text.take(180))
        }
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    }
}
