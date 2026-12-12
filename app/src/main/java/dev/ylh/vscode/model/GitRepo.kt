package dev.ylh.vscode.model

import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.Inflater

enum class GitChangeKind(val letter: String) {
    MODIFIED("M"),
    DELETED("D"),
    UNTRACKED("U"),
    ADDED("A")
}

data class GitChange(val file: File, val path: String, val kind: GitChangeKind)

data class GitCommit(val hash: String, val shortHash: String, val message: String, val author: String, val parent: String?)

private data class IndexEntry(val path: String, val sha: String, val size: Long, val modified: Long)

class GitRepo(private val root: File) {

    val gitDir = File(root, ".git")

    fun isRepository(): Boolean = File(gitDir, "HEAD").exists()

    fun init(): Boolean = runCatching {
        File(gitDir, "objects").mkdirs()
        File(gitDir, "refs/heads").mkdirs()
        File(gitDir, "HEAD").writeText("ref: refs/heads/main\n")
        File(gitDir, "config").writeText("[core]\n\trepositoryformatversion = 0\n\tfilemode = true\n\tbare = false\n")
        File(gitDir, "description").writeText("Unnamed repository\n")
        true
    }.getOrDefault(false)

    fun branch(): String {
        if (!isRepository()) {
            return ""
        }
        val head = runCatching { File(gitDir, "HEAD").readText().trim() }.getOrNull() ?: return ""
        return when {
            head.startsWith("ref: refs/heads/") -> head.removePrefix("ref: refs/heads/")
            head.length >= 7 -> head.take(7)
            else -> head
        }
    }

    fun status(limit: Int = 2000): List<GitChange> {
        if (!isRepository()) {
            return emptyList()
        }
        val entries = readIndex()
        val indexed = entries.associateBy { it.path }
        val changes = ArrayList<GitChange>()
        for (entry in entries) {
            val file = File(root, entry.path)
            if (!file.exists()) {
                changes.add(GitChange(file, entry.path, GitChangeKind.DELETED))
                continue
            }
            val changed = file.length() != entry.size ||
                runCatching { hashFile(file) != entry.sha }.getOrDefault(false)
            if (changed) {
                changes.add(GitChange(file, entry.path, GitChangeKind.MODIFIED))
            }
        }
        val untracked = ArrayList<String>()
        collectFiles(root, "", untracked, limit)
        for (path in untracked) {
            if (!indexed.containsKey(path)) {
                changes.add(GitChange(File(root, path), path, GitChangeKind.UNTRACKED))
            }
        }
        return changes.sortedBy { it.path }
    }

    fun log(limit: Int = 20): List<GitCommit> {
        if (!isRepository()) {
            return emptyList()
        }
        val commits = ArrayList<GitCommit>()
        val seen = HashSet<String>()
        var sha = headSha()
        while (sha != null && commits.size < limit && seen.add(sha)) {
            val content = readObject(sha) ?: break
            val commit = parseCommit(sha, content) ?: break
            commits.add(commit)
            sha = commit.parent
        }
        return commits
    }

    private fun headSha(): String? {
        val head = runCatching { File(gitDir, "HEAD").readText().trim() }.getOrNull() ?: return null
        if (!head.startsWith("ref: ")) {
            return head
        }
        val ref = head.removePrefix("ref: ")
        val refFile = File(gitDir, ref)
        if (refFile.exists()) {
            return runCatching { refFile.readText().trim() }.getOrNull()
        }
        val packed = runCatching { File(gitDir, "packed-refs").readText() }.getOrNull() ?: return null
        for (line in packed.lineSequence()) {
            val parts = line.trim().split(" ")
            if (parts.size == 2 && parts[1] == ref) {
                return parts[0]
            }
        }
        return null
    }

    private fun readObject(sha: String): String? {
        if (sha.length < 4) {
            return null
        }
        val file = File(gitDir, "objects/" + sha.substring(0, 2) + "/" + sha.substring(2))
        if (!file.exists()) {
            return null
        }
        return runCatching {
            val compressed = file.readBytes()
            val inflater = Inflater()
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    break
                }
                out.write(buffer, 0, count)
            }
            inflater.end()
            String(out.toByteArray(), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun parseCommit(sha: String, raw: String): GitCommit? {
        val body = raw.substringAfter('\u0000', raw)
        var message = ""
        var author = ""
        var parent: String? = null
        var inHeader = true
        for (line in body.lineSequence()) {
            if (inHeader) {
                if (line.isEmpty()) {
                    inHeader = false
                    continue
                }
                when {
                    line.startsWith("parent ") -> if (parent == null) parent = line.removePrefix("parent ").trim()
                    line.startsWith("author ") -> author = line.removePrefix("author ").substringBeforeLast(" ").trim()
                }
            } else {
                message = message + line + "\n"
            }
        }
        val trimmed = message.trim()
        if (trimmed.isEmpty() && author.isEmpty()) {
            return null
        }
        return GitCommit(sha, sha.take(7), trimmed, author, parent)
    }

    private fun readIndex(): List<IndexEntry> {
        val file = File(gitDir, "index")
        if (!file.exists()) {
            return emptyList()
        }
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size < 12) {
                return emptyList()
            }
            val signature = String(bytes, 0, 4, Charsets.US_ASCII)
            if (signature != "DIRC") {
                return emptyList()
            }
            val version = readInt(bytes, 4)
            if (version != 2 && version != 3) {
                return emptyList()
            }
            val count = readInt(bytes, 8)
            var offset = 12
            val entries = ArrayList<IndexEntry>()
            var index = 0
            while (index < count && offset + 62 <= bytes.size) {
                val modified = readInt(bytes, offset + 8).toLong() and 0xFFFFFFFFL
                val size = readInt(bytes, offset + 36).toLong() and 0xFFFFFFFFL
                val sha = toHex(bytes, offset + 40, 20)
                val nameStart = offset + 62
                var nameEnd = nameStart
                while (nameEnd < bytes.size && bytes[nameEnd] != 0.toByte()) {
                    nameEnd++
                }
                val path = String(bytes, nameStart, nameEnd - nameStart, Charsets.UTF_8)
                entries.add(IndexEntry(path, sha, size, modified))
                val total = 62 + (nameEnd - nameStart) + 1
                val padded = ((total + 7) / 8) * 8
                offset += padded
                index++
            }
            entries
        }.getOrDefault(emptyList())
    }

    private fun collectFiles(directory: File, prefix: String, out: MutableList<String>, limit: Int) {
        if (out.size >= limit) {
            return
        }
        val children = directory.listFiles() ?: return
        for (child in children) {
            if (out.size >= limit) {
                return
            }
            if (child.name == ".git") {
                continue
            }
            val path = if (prefix.isEmpty()) child.name else prefix + "/" + child.name
            if (child.isDirectory) {
                collectFiles(child, path, out, limit)
            } else {
                out.add(path)
            }
        }
    }

    private fun hashFile(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        digest.update("blob ".toByteArray())
        digest.update(file.length().toString().toByteArray())
        digest.update(0.toByte())
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) {
                    break
                }
                digest.update(buffer, 0, read)
            }
        }
        return toHex(digest.digest(), 0, 20)
    }

    private fun readInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
    }

    private fun toHex(bytes: ByteArray, offset: Int, length: Int): String {
        val builder = StringBuilder(length * 2)
        for (index in offset until offset + length) {
            val value = bytes[index].toInt() and 0xFF
            builder.append(HEX[value ushr 4])
            builder.append(HEX[value and 0x0F])
        }
        return builder.toString()
    }

    companion object {
        private const val HEX = "0123456789abcdef"
    }
}
