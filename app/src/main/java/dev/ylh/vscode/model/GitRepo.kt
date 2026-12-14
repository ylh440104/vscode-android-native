package dev.ylh.vscode.model

import java.io.File

enum class GitChangeKind(val letter: String) {
    MODIFIED("M"),
    DELETED("D"),
    UNTRACKED("U"),
    ADDED("A")
}

data class GitChange(val file: File, val path: String, val kind: GitChangeKind)

data class GitCommit(val hash: String, val shortHash: String, val message: String, val author: String, val parent: String?)

class GitRepo(private val root: File) {

    private val git = NativeGit(root)

    fun isRepository(): Boolean = git.isRepository()

    fun init(): Boolean = git.init()

    fun branch(): String = git.headBranch()

    fun status(limit: Int = 2000): List<GitChange> {
        if (!isRepository()) {
            return emptyList()
        }
        val payload = git.status()
        val array = payload.optJSONArray("changes") ?: return emptyList()
        val result = ArrayList<GitChange>()
        for (index in 0 until minOf(array.length(), limit)) {
            val item = array.getJSONObject(index)
            val path = item.optString("path")
            val kind = when (item.optString("kind")) {
                "A" -> GitChangeKind.ADDED
                "D" -> GitChangeKind.DELETED
                "U" -> GitChangeKind.UNTRACKED
                else -> GitChangeKind.MODIFIED
            }
            result.add(GitChange(File(root, path), path, kind))
        }
        return result
    }

    fun log(limit: Int = 20): List<GitCommit> {
        if (!isRepository()) {
            return emptyList()
        }
        val array = git.log(limit, 0)
        val result = ArrayList<GitCommit>()
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val parents = item.optJSONArray("parents")
            val parent = if (parents != null && parents.length() > 0) parents.optString(0) else null
            result.add(
                GitCommit(
                    item.optString("hash"),
                    item.optString("shortHash"),
                    item.optString("message"),
                    item.optString("author"),
                    parent
                )
            )
        }
        return result
    }
}
