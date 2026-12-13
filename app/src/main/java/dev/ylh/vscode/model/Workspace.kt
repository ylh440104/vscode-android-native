package dev.ylh.vscode.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

data class TreeRow(val file: File, val depth: Int)

data class SearchHit(val file: File, val line: Int, val column: Int, val preview: String)

class Workspace(val root: File) {

    var revision by mutableStateOf(0)
        private set

    init {
        if (!root.exists()) {
            root.mkdirs()
        }
    }

    fun refresh() {
        revision++
    }

    fun ensureSeed() {
        if (root.list()?.isNotEmpty() == true) {
            return
        }
        root.mkdirs()
        writeSeed("README.md", readmeSeed)
        writeSeed("package.json", packageSeed)
        writeSeed("src/main.kt", kotlinSeed)
        writeSeed("src/app.js", javascriptSeed)
        writeSeed("src/styles.css", cssSeed)
        writeSeed("go.mod", goModSeed)
        writeSeed("main.go", goSeed)
        writeSeed("src/main.rs", rustSeed)
        revision++
    }

    fun childrenOf(directory: File): List<File> {
        val entries = directory.listFiles() ?: return emptyList()
        return entries.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }

    fun createFile(parent: File, name: String): File? {
        return runCatching {
            val file = File(parent, uniqueName(parent, name))
            if (file.createNewFile()) {
                revision++
                file
            } else {
                null
            }
        }.getOrNull()
    }

    fun createDirectory(parent: File, name: String): File? {
        return runCatching {
            val directory = File(parent, uniqueName(parent, name))
            if (directory.mkdirs()) {
                revision++
                directory
            } else {
                null
            }
        }.getOrNull()
    }

    fun write(file: File, content: String): Boolean {
        return runCatching {
            file.parentFile?.mkdirs()
            file.writeText(content)
            revision++
            true
        }.getOrDefault(false)
    }

    fun delete(target: File): Boolean {
        val removed = target.deleteRecursively()
        if (removed) {
            revision++
        }
        return removed
    }

    fun rename(target: File, newName: String): File? {
        val destination = File(target.parentFile, newName)
        if (destination.exists()) {
            return null
        }
        return if (target.renameTo(destination)) {
            revision++
            destination
        } else {
            null
        }
    }

    fun search(query: String, limit: Int = 200): List<SearchHit> {
        if (query.isEmpty()) {
            return emptyList()
        }
        val hits = ArrayList<SearchHit>()
        walk(root) { file ->
            if (hits.size >= limit || file.length() > 512_000L) {
                return@walk
            }
            val text = runCatching { file.readText() }.getOrNull() ?: return@walk
            if (!text.contains(query, ignoreCase = true)) {
                return@walk
            }
            val lines = text.split('\n')
            lines.forEachIndexed { index, line ->
                val column = line.indexOf(query, ignoreCase = true)
                if (column >= 0 && hits.size < limit) {
                    hits.add(SearchHit(file, index + 1, column + 1, line.trim()))
                }
            }
        }
        return hits
    }

    private fun walk(directory: File, action: (File) -> Unit) {
        val children = directory.listFiles() ?: return
        for (child in children) {
            if (child.name.startsWith(".")) {
                continue
            }
            if (child.isDirectory) {
                walk(child, action)
            } else {
                action(child)
            }
        }
    }

    private fun uniqueName(parent: File, name: String): String {
        if (!File(parent, name).exists()) {
            return name
        }
        val extension = name.substringAfterLast('.', "")
        val base = if (extension.isEmpty()) name else name.dropLast(extension.length + 1)
        var index = 1
        while (true) {
            val candidate = if (extension.isEmpty()) base + "-" + index else base + "-" + index + "." + extension
            if (!File(parent, candidate).exists()) {
                return candidate
            }
            index++
        }
    }

    private fun writeSeed(path: String, content: String) {
        val file = File(root, path)
        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    private val readmeSeed = """
# Visual Studio Code

Native Android port of the editor.

## Start

- Open a file in the Explorer
- Edit and save with the title bar actions
- Use the command palette for every action

## Layout

The workbench mirrors the desktop layout: title bar, activity bar, side bar, editor group and status bar.
""".trimIndent()

    private val packageSeed = """
{
  "name": "vscode-android-workspace",
  "version": "1.0.0",
  "private": true,
  "scripts": {
    "start": "node src/app.js"
  },
  "dependencies": {
    "express": "^4.19.2"
  }
}
""".trimIndent()

    private val kotlinSeed = """
package dev.sample

import java.time.Instant

data class Greeting(val message: String, val timestamp: Long)

fun greet(name: String): Greeting {
    val now = Instant.now().toEpochMilli()
    return Greeting("Hello, " + name, now)
}

fun main() {
    val greeting = greet("Visual Studio Code")
    println(greeting.message)
    for (index in 1..3) {
        println("iteration " + index)
    }
}
""".trimIndent()

    private val javascriptSeed = """
const express = require("express");

const app = express();
const port = 3000;

app.get("/", (request, response) => {
  response.send("Hello from VS Code for Android");
});

app.listen(port, () => {
  console.log("server ready on port " + port);
});
""".trimIndent()

    private val rustSeed = """
fn greet(name: &str) -> String {
    format!("Hello, {}", name)
}

fn main() {
    println!("{}", greet("Visual Studio Code"));
}
""".trimIndent()

    private val goModSeed = """
module example.com/demo

go 1.21
""".trimIndent()

    private val goSeed = """
package main

import "fmt"

func Greet(name string) string {
	return "Hello, " + name
}

func main() {
	fmt.Println(Greet("Visual Studio Code"))
}
""".trimIndent()

    private val cssSeed = """
:root {
  --background: #1e1e1e;
  --foreground: #d4d4d4;
  --accent: #007acc;
}

body {
  margin: 0;
  background: var(--background);
  color: var(--foreground);
  font-family: "Segoe UI", sans-serif;
}

button:focus {
  outline: 1px solid var(--accent);
}
""".trimIndent()
}
