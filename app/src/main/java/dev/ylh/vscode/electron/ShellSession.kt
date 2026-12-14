package dev.ylh.vscode.electron

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class ShellSession(private val root: File) {

    val id: String = UUID.randomUUID().toString()

    private val process: Process
    private val writer: BufferedWriter
    private val buffer = StringBuilder()
    private val lock = Any()

    init {
        val builder = ProcessBuilder("/system/bin/sh", "-i")
        builder.directory(root)
        builder.redirectErrorStream(true)
        val environment = builder.environment()
        environment["HOME"] = root.parentFile?.absolutePath ?: root.absolutePath
        environment["PWD"] = root.absolutePath
        environment["TERM"] = "xterm-256color"
        environment["PS1"] = "\$ "
        process = builder.start()
        writer = BufferedWriter(OutputStreamWriter(process.outputStream, Charsets.UTF_8))
        Thread {
            runCatching {
                val reader = BufferedReader(InputStreamReader(process.inputStream, Charsets.UTF_8))
                val chunk = CharArray(4096)
                while (true) {
                    val count = reader.read(chunk)
                    if (count < 0) {
                        break
                    }
                    synchronized(lock) {
                        buffer.append(chunk, 0, count)
                        if (buffer.length > 200000) {
                            buffer.delete(0, buffer.length - 200000)
                        }
                    }
                }
            }
        }.apply { isDaemon = true }.start()
    }

    fun write(data: String): Boolean {
        return runCatching {
            writer.write(data)
            writer.flush()
            true
        }.getOrDefault(false)
    }

    fun read(offset: Int): Pair<String, Int> {
        return synchronized(lock) {
            val start = offset.coerceIn(0, buffer.length)
            val text = buffer.substring(start)
            (text to buffer.length)
        }
    }

    fun close() {
        runCatching { writer.close() }
        runCatching { process.destroy() }
    }

    companion object {
        private val sessions = ConcurrentHashMap<String, ShellSession>()

        fun start(root: File): ShellSession {
            val session = ShellSession(root)
            sessions[session.id] = session
            return session
        }

        fun get(id: String): ShellSession? = sessions[id]

        fun stop(id: String) {
            sessions.remove(id)?.close()
        }

        fun stopAll() {
            sessions.keys.toList().forEach { stop(it) }
        }
    }
}
