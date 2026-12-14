package dev.ylh.vscode.model

import org.eclipse.jgit.api.Git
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

    fun diff(path: String, staged: Boolean, commit: String): String {
        val repository = open() ?: return ""
        return repository.use { repo ->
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
                    } else if (staged) {
                        command.setCached(true)
                    } else {
                        val head = runCatching { repo.parseCommit(repo.resolve(Constants.HEAD)) }.getOrNull()
                        command.setOldTree(treeIterator(repo, head?.tree?.id?.name))
                        command.setNewTree(org.eclipse.jgit.treewalk.FileTreeIterator(repo))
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