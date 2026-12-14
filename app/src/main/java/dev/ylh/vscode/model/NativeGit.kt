package dev.ylh.vscode.model

import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.MergeResult
import org.eclipse.jgit.diff.DiffEntry
import org.eclipse.jgit.diff.DiffFormatter
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.lib.ObjectId
import org.eclipse.jgit.lib.PersonIdent
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.revwalk.RevCommit
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.storage.file.FileRepositoryBuilder
import org.eclipse.jgit.treewalk.AbstractTreeIterator
import org.eclipse.jgit.treewalk.CanonicalTreeParser
import java.io.ByteArrayOutputStream
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class NativeGit(private val root: File) {

    private fun open(): Repository? {
        val gitDir = File(root, ".git")
        if (!File(gitDir, "HEAD").exists()) {
            return null
        }
        return runCatching {
            FileRepositoryBuilder()
                .setGitDir(gitDir)
                .setWorkTree(root)
                .readEnvironment()
                .findGitDir()
                .build()
        }.getOrNull()
    }

    fun isRepository(): Boolean = open()?.use { true } ?: false

    fun init(): Boolean {
        if (isRepository()) {
            val index = File(root, ".git/index")
            if (index.exists()) {
                val readable = runCatching {
                    open()?.use { it.readDirCache()?.entryCount }
                }.getOrNull()
                if (readable == null) {
                    index.delete()
                }
            }
            return true
        }
        return runCatching {
            Git.init().setDirectory(root).setInitialBranch("main").call().use { true }
        }.getOrDefault(false)
    }

    fun headBranch(): String {
        val repository = open() ?: return ""
        return repository.use {
            runCatching { it.branch }.getOrDefault("")
        }
    }

    fun status(): JSONObject {
        val repository = open() ?: return JSONObject().put("isRepository", false).put("changes", JSONArray())
        return repository.use { repo ->
            val payload = JSONObject().put("isRepository", true).put("branch", repo.branch)
            val changes = JSONArray()
            val git = Git(repo)
            val status = runCatching { git.status().call() }.getOrNull()
            if (status != null) {
                fun add(path: String, kind: String, staged: Boolean) {
                    changes.put(JSONObject().put("path", path).put("kind", kind).put("staged", staged))
                }
                status.added.forEach { add(it, "A", true) }
                status.changed.forEach { add(it, "M", true) }
                status.removed.forEach { add(it, "D", true) }
                status.modified.forEach { add(it, "M", false) }
                status.missing.forEach { add(it, "D", false) }
                status.untracked.forEach { add(it, "U", false) }
                status.conflicting.forEach { add(it, "!", false) }
            }
            payload.put("changes", changes)
            payload.put("head", runCatching { repo.resolve(Constants.HEAD)?.name ?: "" }.getOrDefault(""))
            payload
        }
    }

    fun log(limit: Int, skip: Int): JSONArray {
        val repository = open() ?: return JSONArray()
        return repository.use { repo ->
            val commits = JSONArray()
            val refs = HashMap<String, MutableList<String>>()
            runCatching {
                repo.refDatabase.getRefsByPrefix(Constants.R_REFS).forEach { ref ->
                    val target = ref.objectId?.name ?: return@forEach
                    val short = when {
                        ref.name.startsWith("refs/heads/") -> ref.name.removePrefix("refs/heads/")
                        ref.name.startsWith("refs/tags/") -> "tag:" + ref.name.removePrefix("refs/tags/")
                        ref.name.startsWith("refs/remotes/") -> ref.name.removePrefix("refs/remotes/")
                        else -> ref.name
                    }
                    refs.getOrPut(target) { ArrayList() }.add(short)
                }
            }
            RevWalk(repo).use { walk ->
                val head = runCatching { repo.resolve(Constants.HEAD) }.getOrNull()
                if (head != null) {
                    walk.markStart(walk.parseCommit(head))
                    var index = 0
                    for (commit in walk) {
                        if (index < skip) {
                            index += 1
                            continue
                        }
                        if (commits.length() >= limit) {
                            break
                        }
                        index += 1
                        val parents = JSONArray()
                        commit.parents.forEach { parents.put(it.name) }
                        val decorations = JSONArray()
                        refs[commit.name]?.forEach { decorations.put(it) }
                        commits.put(
                            JSONObject()
                                .put("hash", commit.name)
                                .put("shortHash", commit.name.take(8))
                                .put("parents", parents)
                                .put("refs", decorations)
                                .put("author", commit.authorIdent.name)
                                .put("email", commit.authorIdent.emailAddress)
                                .put("time", commit.commitTime.toLong() * 1000L)
                                .put("subject", commit.shortMessage)
                                .put("message", commit.fullMessage)
                        )
                    }
                }
            }
            commits
        }
    }

    fun branches(): JSONObject {
        val repository = open() ?: return JSONObject().put("branches", JSONArray()).put("current", "")
        return repository.use { repo ->
            val branches = JSONArray()
            Git(repo).branchList().call().forEach { ref ->
                branches.put(JSONObject().put("name", Repository.shortenRefName(ref.name)).put("hash", ref.objectId?.name ?: ""))
            }
            JSONObject().put("branches", branches).put("current", repo.branch)
        }
    }

    fun checkout(name: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                Git(repo).checkout().setName(name).call()
                JSONObject().put("ok", true).put("branch", repo.branch)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "checkout failed") }
        }
    }

    fun stage(path: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                val git = Git(repo)
                val pattern = if (path.isBlank()) "." else path
                git.add().addFilepattern(pattern).call()
                git.add().setUpdate(true).addFilepattern(pattern).call()
                JSONObject().put("ok", true)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "stage failed") }
        }
    }

    fun unstage(path: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                val pattern = if (path.isBlank()) "." else path
                Git(repo).reset().addPath(pattern).call()
                JSONObject().put("ok", true)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "unstage failed") }
        }
    }

    fun discard(path: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                val pattern = if (path.isBlank()) "." else path
                Git(repo).checkout().addPath(pattern).call()
                JSONObject().put("ok", true)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "discard failed") }
        }
    }

    fun commit(message: String, author: String, email: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                val ident = PersonIdent(author, email)
                val commit = Git(repo).commit()
                    .setMessage(message)
                    .setAuthor(ident)
                    .setCommitter(ident)
                    .call()
                JSONObject().put("ok", true).put("commit", commit.name).put("branch", repo.branch)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "commit failed") }
        }
    }

    fun createBranch(name: String, checkout: Boolean): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                val git = Git(repo)
                git.branchCreate().setName(name).setStartPoint(Constants.HEAD).call()
                if (checkout) {
                    git.checkout().setName(name).call()
                }
                JSONObject().put("ok", true).put("branch", repo.branch)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "branch create failed") }
        }
    }

    fun deleteBranch(name: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            val exists = runCatching { repo.findRef("refs/heads/" + name) != null }.getOrDefault(false)
            if (!exists) {
                return@use JSONObject().put("ok", false).put("error", "unknown branch")
            }
            runCatching {
                Git(repo).branchDelete().setBranchNames(name).call()
                JSONObject().put("ok", true)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "branch delete failed") }
        }
    }

    fun merge(name: String, message: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                val commit = repo.resolve(name)
                    ?: return@runCatching JSONObject().put("ok", false).put("error", "unknown branch")
                val result = Git(repo).merge().include(commit).setMessage(message).call()
                val status = result.mergeStatus
                JSONObject()
                    .put(
                        "ok",
                        status == org.eclipse.jgit.api.MergeResult.MergeStatus.MERGED ||
                            status == org.eclipse.jgit.api.MergeResult.MergeStatus.ALREADY_UP_TO_DATE ||
                            status == org.eclipse.jgit.api.MergeResult.MergeStatus.FAST_FORWARD
                    )
                    .put("status", status.name)
                    .put("conflicts", status == org.eclipse.jgit.api.MergeResult.MergeStatus.CONFLICTING)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "merge failed") }
        }
    }

    fun stash(action: String, message: String, index: Int): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                val git = Git(repo)
                when (action) {
                    "create" -> {
                        val commit = git.stashCreate().setWorkingDirectoryMessage(message).call()
                        JSONObject().put("ok", commit != null).put("commit", commit?.name ?: "")
                    }
                    "list" -> {
                        val entries = JSONArray()
                        git.stashList().call().forEach { entry ->
                            entries.put(
                                JSONObject()
                                    .put("hash", entry.name)
                                    .put("message", entry.shortMessage)
                                    .put("time", entry.commitTime.toLong() * 1000L)
                            )
                        }
                        JSONObject().put("ok", true).put("entries", entries)
                    }
                    "apply", "pop" -> {
                        git.stashApply().setStashRef("stash@{" + index + "}").call()
                        if (action == "pop") {
                            git.stashDrop().setStashRef(index).call()
                        }
                        JSONObject().put("ok", true)
                    }
                    else -> JSONObject().put("ok", false).put("error", "unknown stash action")
                }
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "stash failed") }
        }
    }

    fun tags(): JSONArray {
        val repository = open() ?: return JSONArray()
        return repository.use { repo ->
            val result = JSONArray()
            runCatching {
                repo.refDatabase.getRefsByPrefix(Constants.R_TAGS).forEach { ref ->
                    result.put(JSONObject().put("name", Repository.shortenRefName(ref.name)).put("hash", ref.objectId?.name ?: ""))
                }
            }
            result
        }
    }

    fun createTag(name: String, message: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                val command = Git(repo).tag().setName(name)
                if (message.isNotBlank()) {
                    command.setMessage(message)
                }
                command.call()
                JSONObject().put("ok", true)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "tag failed") }
        }
    }

    fun setRemote(owner: String, name: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                val url = "https://github.com/" + owner + "/" + name + ".git"
                val config = repo.config
                config.setString("remote", "origin", "url", url)
                config.setString("remote", "origin", "fetch", "+refs/heads/*:refs/remotes/origin/*")
                config.save()
                JSONObject().put("ok", true).put("url", url)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "set remote failed") }
        }
    }

    private fun credentials(token: String) = org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider(token, "")

    fun fetch(token: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                Git(repo).fetch()
                    .setRemote("origin")
                    .setCredentialsProvider(credentials(token))
                    .call()
                JSONObject().put("ok", true)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "fetch failed") }
        }
    }

    fun pull(token: String, branch: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                val command = Git(repo).pull()
                    .setRemote("origin")
                    .setCredentialsProvider(credentials(token))
                if (branch.isNotBlank()) {
                    command.setRemoteBranchName(branch)
                }
                val result = command.call()
                JSONObject()
                    .put("ok", result.mergeResult != null)
                    .put("status", result.mergeResult?.mergeStatus?.name ?: "")
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "pull failed") }
        }
    }

    fun pushRemote(token: String, branch: String): JSONObject {
        val repository = open() ?: return JSONObject().put("ok", false)
        return repository.use { repo ->
            runCatching {
                val name = if (branch.isNotBlank()) branch else repo.branch
                val results = Git(repo).push()
                    .setRemote("origin")
                    .setCredentialsProvider(credentials(token))
                    .add("refs/heads/" + name + ":refs/heads/" + name)
                    .call()
                var ok = false
                for (pushResult in results) {
                    if (pushResult.remoteUpdates.isNotEmpty() && pushResult.remoteUpdates.all {
                            it.status == org.eclipse.jgit.transport.RemoteRefUpdate.Status.OK ||
                                it.status == org.eclipse.jgit.transport.RemoteRefUpdate.Status.UP_TO_DATE
                        }
                    ) {
                        ok = true
                    }
                }
                JSONObject().put("ok", ok)
            }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: "push failed") }
        }
    }

    fun commitFiles(hash: String): JSONArray {
        val repository = open() ?: return JSONArray()
        return repository.use { repo ->
            val result = JSONArray()
            runCatching {
                val walk = RevWalk(repo)
                val parsed = walk.parseCommit(ObjectId.fromString(hash))
                val parent = if (parsed.parentCount > 0) walk.parseCommit(parsed.getParent(0)) else null
                val entries = Git(repo).diff()
                    .setOldTree(treeIterator(repo, parent?.tree?.id?.name))
                    .setNewTree(treeIterator(repo, parsed.tree.id.name))
                    .call()
                entries.forEach { entry ->
                    val path = if (entry.changeType == DiffEntry.ChangeType.DELETE) entry.oldPath else entry.newPath
                    result.put(
                        JSONObject()
                            .put("path", path)
                            .put("changeType", entry.changeType.name)
                    )
                }
            }
            result
        }
    }

    fun diff(path: String, staged: Boolean, commit: String): String {
        val repository = open() ?: return ""
        return repository.use { repo ->
            if (commit.isBlank() && !staged) {
                val targets = if (path.isNotBlank()) {
                    listOf(path)
                } else {
                    val array = status().optJSONArray("changes") ?: JSONArray()
                    (0 until array.length()).map { array.getJSONObject(it).optString("path") }
                }
                val builder = StringBuilder()
                targets.forEach { target -> builder.append(worktreeDiff(repo, target)) }
                return@use builder.toString()
            }
            val output = ByteArrayOutputStream()
            val failure = runCatching {
                DiffFormatter(output).use { formatter ->
                    formatter.setRepository(repo)
                    val command = Git(repo).diff()
                    if (commit.isNotBlank()) {
                        val walk = RevWalk(repo)
                        val parsed = walk.parseCommit(ObjectId.fromString(commit))
                        val parent = if (parsed.parentCount > 0) walk.parseCommit(parsed.getParent(0)) else null
                        command.setOldTree(treeIterator(repo, parent?.tree?.id?.name))
                        command.setNewTree(treeIterator(repo, parsed.tree.id.name))
                    } else {
                        command.setCached(true)
                    }
                    if (path.isNotBlank()) {
                        command.setPathFilter(org.eclipse.jgit.treewalk.filter.PathFilter.create(path))
                    }
                    command.call().forEach { entry -> formatter.format(entry) }
                }
            }.exceptionOrNull()
            if (failure != null) {
                output.write(("diff error: " + failure + "\n").toByteArray())
            }
            String(output.toByteArray(), Charsets.UTF_8)
        }
    }

    private fun worktreeDiff(repo: Repository, path: String): String {
        val cache = runCatching { repo.readDirCache() }.getOrNull()
        val entry = cache?.let { runCatching { it.getEntry(path) }.getOrNull() }
        val oldText = entry?.let { runCatching { String(repo.open(it.objectId).bytes, Charsets.UTF_8) }.getOrNull() }
        val file = File(root, path)
        val newText = if (file.isFile) runCatching { file.readText() }.getOrNull() else null
        if (oldText == newText) {
            return ""
        }
        val oldLines = (oldText ?: "").split("\n")
        val newLines = (newText ?: "").split("\n")
        val builder = StringBuilder()
        builder.append("diff --git a/").append(path).append(" b/").append(path).append("\n")
        builder.append(if (oldText == null) "--- /dev/null\n" else "--- a/" + path + "\n")
        builder.append(if (newText == null) "+++ /dev/null\n" else "+++ b/" + path + "\n")
        builder.append("@@ -1,").append(oldLines.size).append(" +1,").append(newLines.size).append(" @@\n")
        val n = oldLines.size
        val m = newLines.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (oldLines[i] == newLines[j]) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
            }
        }
        var i = 0
        var j = 0
        while (i < n && j < m) {
            if (oldLines[i] == newLines[j]) {
                builder.append(' ').append(oldLines[i]).append('\n')
                i += 1
                j += 1
            } else if (dp[i + 1][j] >= dp[i][j + 1]) {
                builder.append('-').append(oldLines[i]).append('\n')
                i += 1
            } else {
                builder.append('+').append(newLines[j]).append('\n')
                j += 1
            }
        }
        while (i < n) {
            builder.append('-').append(oldLines[i]).append('\n')
            i += 1
        }
        while (j < m) {
            builder.append('+').append(newLines[j]).append('\n')
            j += 1
        }
        return builder.toString()
    }

    private fun treeIterator(repo: Repository, treeish: String?): AbstractTreeIterator {
        if (treeish.isNullOrBlank()) {
            return org.eclipse.jgit.treewalk.EmptyTreeIterator()
        }
        val parser = CanonicalTreeParser()
        repo.newObjectReader().use { reader ->
            parser.reset(reader, ObjectId.fromString(treeish))
        }
        return parser
    }
}