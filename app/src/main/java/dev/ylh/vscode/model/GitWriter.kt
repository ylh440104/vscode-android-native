package dev.ylh.vscode.model

import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.Deflater

object GitWriter {

    fun commit(root: File, message: String, authorName: String, authorEmail: String): String? {
        return runCatching {
            val gitDir = File(root, ".git")
            if (!File(gitDir, "HEAD").exists()) {
                return null
            }
            val treeSha = writeTree(gitDir, root) ?: return null
            val parent = headSha(gitDir)
            val timestamp = System.currentTimeMillis() / 1000
            val identity = authorName + " <" + authorEmail + "> " + timestamp + " +0000"
            val builder = StringBuilder()
            builder.append("tree ").append(treeSha).append('\n')
            if (parent != null) {
                builder.append("parent ").append(parent).append('\n')
            }
            builder.append("author ").append(identity).append('\n')
            builder.append("committer ").append(identity).append('\n')
            builder.append('\n')
            builder.append(message).append('\n')
            val commitSha = writeObject(gitDir, "commit", builder.toString().toByteArray())
            updateRef(gitDir, commitSha)
            writeIndex(gitDir, root)
            commitSha
        }.getOrNull()
    }

    fun headSha(gitDir: File): String? {
        val head = runCatching { File(gitDir, "HEAD").readText().trim() }.getOrNull() ?: return null
        if (!head.startsWith("ref: ")) {
            return head
        }
        val refFile = File(gitDir, head.removePrefix("ref: "))
        if (!refFile.exists()) {
            return null
        }
        return runCatching { refFile.readText().trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun updateRef(gitDir: File, sha: String) {
        val head = File(gitDir, "HEAD").readText().trim()
        if (head.startsWith("ref: ")) {
            val refFile = File(gitDir, head.removePrefix("ref: "))
            refFile.parentFile?.mkdirs()
            refFile.writeText(sha + "\n")
        } else {
            File(gitDir, "HEAD").writeText(sha + "\n")
        }
    }

    private fun writeTree(gitDir: File, directory: File): String? {
        val children = directory.listFiles()?.filter { it.name != ".git" }?.sortedBy { it.name } ?: return null
        val buffer = ByteArrayOutputStream()
        for (child in children) {
            if (child.isDirectory) {
                val sha = writeTree(gitDir, child) ?: continue
                buffer.write("40000 ".toByteArray())
                buffer.write(child.name.toByteArray())
                buffer.write(0)
                buffer.write(hexToBytes(sha))
            } else {
                val content = runCatching { child.readBytes() }.getOrNull() ?: continue
                val sha = writeObject(gitDir, "blob", content)
                buffer.write("100644 ".toByteArray())
                buffer.write(child.name.toByteArray())
                buffer.write(0)
                buffer.write(hexToBytes(sha))
            }
        }
        return writeObject(gitDir, "tree", buffer.toByteArray())
    }

    private fun writeObject(gitDir: File, type: String, content: ByteArray): String {
        val header = ByteArrayOutputStream()
        header.write(type.toByteArray())
        header.write(' '.code)
        header.write(content.size.toString().toByteArray())
        header.write(0)
        val store = header.toByteArray() + content
        val sha = sha1(store)
        val directory = File(gitDir, "objects/" + sha.substring(0, 2))
        directory.mkdirs()
        val file = File(directory, sha.substring(2))
        if (!file.exists()) {
            file.writeBytes(deflate(store))
        }
        return sha
    }

    private fun writeIndex(gitDir: File, root: File) {
        val files = ArrayList<String>()
        collect(root, "", files)
        val buffer = ByteArrayOutputStream()
        buffer.write("DIRC".toByteArray())
        writeInt(buffer, 2)
        writeInt(buffer, files.size)
        for (relative in files.sorted()) {
            val file = File(root, relative)
            val content = runCatching { file.readBytes() }.getOrNull() ?: continue
            val sha = sha1(("blob " + content.size + "\u0000").toByteArray() + content)
            val entryStart = buffer.size()
            val seconds = (file.lastModified() / 1000).toInt()
            writeInt(buffer, seconds)
            writeInt(buffer, 0)
            writeInt(buffer, seconds)
            writeInt(buffer, 0)
            writeInt(buffer, 0)
            writeInt(buffer, 0)
            writeInt(buffer, 0x81A4)
            writeInt(buffer, 0)
            writeInt(buffer, 0)
            writeInt(buffer, content.size)
            buffer.write(hexToBytes(sha))
            val name = relative.toByteArray()
            val flags = name.size.coerceAtMost(0xFFF)
            buffer.write((flags shr 8) and 0xFF)
            buffer.write(flags and 0xFF)
            buffer.write(name)
            var entryLength = buffer.size() - entryStart
            val padded = ((entryLength + 8) / 8) * 8
            while (entryLength < padded) {
                buffer.write(0)
                entryLength++
            }
        }
        val body = buffer.toByteArray()
        val digest = sha1(body)
        File(gitDir, "index").writeBytes(body + hexToBytes(digest))
    }

    private fun collect(directory: File, prefix: String, out: MutableList<String>) {
        val children = directory.listFiles() ?: return
        for (child in children) {
            if (child.name == ".git") {
                continue
            }
            val path = if (prefix.isEmpty()) child.name else prefix + "/" + child.name
            if (child.isDirectory) {
                collect(child, path, out)
            } else {
                out.add(path)
            }
        }
    }

    private fun writeInt(buffer: ByteArrayOutputStream, value: Int) {
        buffer.write((value ushr 24) and 0xFF)
        buffer.write((value ushr 16) and 0xFF)
        buffer.write((value ushr 8) and 0xFF)
        buffer.write(value and 0xFF)
    }

    private fun deflate(data: ByteArray): ByteArray {
        val deflater = Deflater()
        deflater.setInput(data)
        deflater.finish()
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            output.write(buffer, 0, count)
        }
        deflater.end()
        return output.toByteArray()
    }

    private fun sha1(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(data)
        val builder = StringBuilder(digest.size * 2)
        for (byte in digest) {
            val value = byte.toInt() and 0xFF
            builder.append(HEX[value ushr 4])
            builder.append(HEX[value and 0x0F])
        }
        return builder.toString()
    }

    private fun hexToBytes(hex: String): ByteArray {
        val result = ByteArray(hex.length / 2)
        for (index in result.indices) {
            result[index] = ((HEX.indexOf(hex[index * 2]) shl 4) or HEX.indexOf(hex[index * 2 + 1])).toByte()
        }
        return result
    }

    private const val HEX = "0123456789abcdef"
}
