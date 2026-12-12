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