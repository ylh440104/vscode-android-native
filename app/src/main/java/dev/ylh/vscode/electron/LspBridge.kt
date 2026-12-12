package dev.ylh.vscode.electron

import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentLinkedQueue

class LspBridge(
    private val root: File,
    private val libraryDir: String = "",
    private val toolchains: ToolchainManager? = null
) {

    class QueuedMessage(val language: String, val payload: String)

    private val queue = ConcurrentLinkedQueue<QueuedMessage>()

    private val sessions = HashMap<String, Session>()

    private val inProcess = LspServer(root)

    private interface Session {
        fun send(message: String)
        fun alive(): Boolean
    }

    private inner class InProcessSession(private val language: String) : Session {
        override fun send(message: String) {
            val reply = inProcess.handle(message)
            if (reply != null) {
                queue.add(QueuedMessage(language, reply))
            }
        }

        override fun alive(): Boolean = true
    }

    private inner class ProcessSession(private val process: Process, private val language: String) : Session {
        private val input: OutputStream = process.outputStream
        private val lock = Any()
        private val workspacePrefix = "file://" + root.canonicalPath + "/"

        init {
            Thread({
                readFrames(BufferedInputStream(process.inputStream)) { message ->
                    android.util.Log.i("LspBridge", "stdio recv " + message.length)
                    queue.add(QueuedMessage(language, message.replace(workspacePrefix, "android:/")))
                }
            }, "lsp-stdout").start()
            Thread({
                val text = runCatching { process.errorStream.bufferedReader().use { it.readText() } }.getOrDefault("")
                android.util.Log.i("LspBridge", "stderr: " + text.take(800))
                val code = runCatching { process.waitFor() }.getOrDefault(-1)
                android.util.Log.i("LspBridge", "process exited with " + code)
            }, "lsp-stderr").start()
        }

        override fun send(message: String) {
            val translated = message.replace("android:/", workspacePrefix)
            synchronized(lock) {
                runCatching {
                    val bytes = translated.toByteArray(Charsets.UTF_8)
                    input.write(("Content-Length: " + bytes.size + "\r\n\r\n").toByteArray())
                    input.write(bytes)
                    input.flush()
                }
            }
        }

        override fun alive(): Boolean = process.isAlive
    }

    private inner class TcpSession(private val process: Process, private val socket: Socket, private val language: String) : Session {
        private val input: OutputStream = socket.getOutputStream()
        private val lock = Any()
        private val workspacePrefix = "file://" + root.canonicalPath + "/"

        init {
            Thread({
                try {
                    readFrames(BufferedInputStream(socket.getInputStream())) { message ->
                        android.util.Log.i("LspBridge", "tcp recv " + message.length)
                        queue.add(QueuedMessage(language, message.replace(workspacePrefix, "android:/")))
                    }
                } catch (error: Exception) {
                    android.util.Log.i("LspBridge", "tcp reader stopped: " + error.message)
                }
            }, "lsp-tcp").start()
            Thread({
                val text = runCatching { process.errorStream.bufferedReader().use { it.readText() } }.getOrDefault("")
                android.util.Log.i("LspBridge", "tcp stderr: " + text.take(800))
            }, "lsp-tcp-err").start()
        }

        override fun send(message: String) {
            val translated = message.replace("android:/", workspacePrefix)
            synchronized(lock) {
                runCatching {
                    val bytes = translated.toByteArray(Charsets.UTF_8)
                    input.write(("Content-Length: " + bytes.size + "\r\n\r\n").toByteArray())
                    input.write(bytes)
                    input.flush()
                    android.util.Log.i("LspBridge", "tcp sent " + bytes.size)
                }
            }
        }

        override fun alive(): Boolean = process.isAlive && !socket.isClosed
    }

    fun send(language: String, message: String) {
        val session = sessionFor(language)
        session.send(message)
    }

    fun poll(): List<QueuedMessage> {
        val result = ArrayList<QueuedMessage>()
        while (true) {
            val item = queue.poll() ?: break
            result.add(item)
            if (result.size >= 200) {
                break
            }
        }
        return result
    }

    fun close() {
        for (session in sessions.values) {
            if (session is ProcessSession) {
                runCatching { session.alive() }
            }
        }
        sessions.clear()
    }

    private fun sessionFor(language: String): Session {
        val executable = executableFor(language)
        val key = if (executable != null) executable.name + ":" + language else "in-process"
        val existing = sessions[key]
        if (existing != null && existing.alive()) {
            return existing
        }
        if (executable != null) {
            val started = startProcess(executable, language)
            if (started != null) {
                sessions[key] = started
                return started
            }
        }
        val fallback = sessions.getOrPut("in-process") { InProcessSession("") }
        return fallback
    }

    private fun executableFor(language: String): File? {
        val name = when (language) {
            "go" -> "gopls"
            "rust" -> "rust-analyzer"
            "c", "cpp" -> "clangd"
            else -> return null
        }
        val toolchain = toolchains?.toolchainFor(language)
        if (toolchain == null) {
            android.util.Log.i("LspBridge", "no toolchain installed for " + language)
            return null
        }
        val file = toolchain.binary(name)
        if (file == null) {
            android.util.Log.i("LspBridge", "toolchain has no " + name)
            return null
        }
        return file
    }

    private fun prepareEnvironment(builder: ProcessBuilder, language: String) {
        val home = root.parentFile ?: root
        val environment = builder.environment()
        environment["HOME"] = home.absolutePath
        environment["XDG_CONFIG_HOME"] = File(home, "config").absolutePath
        environment["XDG_CACHE_HOME"] = File(home, "cache").absolutePath
        environment["GOCACHE"] = File(home, "gocache").absolutePath
        environment["GOPATH"] = File(home, "gopath").absolutePath
        val entries = ArrayList<String>()
        val toolchain = toolchains?.toolchainFor(language)
        val goroot = toolchain?.goroot()
        if (goroot != null) {
            environment["GOROOT"] = goroot.absolutePath
            entries.add(File(goroot, "bin").absolutePath)
        }
        val bin = toolchain?.binDirectory()
        if (bin != null) {
            entries.add(bin.absolutePath)
        }
        entries.add("/system/bin")
        entries.add("/system/xbin")
        environment["PATH"] = entries.joinToString(":")
    }

    private fun startTcpProcess(executable: File, arguments: List<String>, language: String): Session? {
        return runCatching {
            val port = ServerSocket(0).use { it.localPort }
            val command = ArrayList<String>()
            command.add(executable.absolutePath)
            command.addAll(arguments)
            command.add("-listen=127.0.0.1:" + port)
            android.util.Log.i("LspBridge", "tcp listening on " + port)
            val builder = ProcessBuilder(command)
                .directory(root)
                .redirectErrorStream(false)
            prepareEnvironment(builder, language)
            val process = builder.start()
            val started = System.currentTimeMillis()
            var socket: Socket? = null
            for (attempt in 0 until 300) {
                socket = runCatching { Socket("127.0.0.1", port) }.getOrNull()
                if (socket != null) {
                    break
                }
                Thread.sleep(100)
            }
            val connected = socket
            if (connected == null) {
                android.util.Log.i("LspBridge", "tcp connect timed out on " + port)
                runCatching { process.destroy() }
                return null
            }
            android.util.Log.i("LspBridge", "tcp connected in " + (System.currentTimeMillis() - started) + "ms")
            TcpSession(process, connected, language)
        }.getOrNull()
    }

    private fun startProcess(executable: File, language: String): Session? {
        android.util.Log.i("LspBridge", "starting " + executable.absolutePath)
        if (executable.name == "gopls") {
            return startTcpProcess(executable, listOf("serve"), language)
        }
        return runCatching {
            val arguments = if (executable.name == "clangd") listOf("--stdio") else emptyList()
            val command = ArrayList<String>()
            command.add(executable.absolutePath)
            command.addAll(arguments)
            val builder = ProcessBuilder(command)
                .directory(root)
                .redirectErrorStream(false)
            prepareEnvironment(builder, language)
            val process = builder.start()
            ProcessSession(process, language)
        }.getOrNull()
    }

    private fun readFrames(input: InputStream, onMessage: (String) -> Unit) {
        while (true) {
            var contentLength = -1
            while (true) {
                val line = readHeaderLine(input) ?: return
                if (line.isEmpty()) {
                    break
                }
                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = line.substringAfter(':').trim().toIntOrNull() ?: -1
                }
            }
            if (contentLength < 0) {
                continue
            }
            val body = ByteArray(contentLength)
            var offset = 0
            while (offset < contentLength) {
                val read = input.read(body, offset, contentLength - offset)
                if (read <= 0) {
                    return
                }
                offset += read
            }
            onMessage(String(body, Charsets.UTF_8))
        }
    }

    private fun readHeaderLine(input: InputStream): String? {
        val builder = StringBuilder()
        while (true) {
            val value = input.read()
            if (value < 0) {
                return if (builder.isEmpty()) null else builder.toString()
            }
            if (value == '\n'.code) {
                return builder.toString().trimEnd('\r')
            }
            builder.append(value.toChar())
        }
    }
}
