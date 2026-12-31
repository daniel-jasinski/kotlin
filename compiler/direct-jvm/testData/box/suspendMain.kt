// WITH_STDLIB
// The JVM starts a `main` that suspends through a method of its own.
// FILE: args.kt
package args

import kotlin.coroutines.*

val log = StringBuilder()

suspend fun later(x: Int): Int = suspendCoroutine { it.resume(x * 2) }

suspend fun main(args: Array<String>) {
    var sum = 0
    for (a in args) sum += later(a.length)
    log.append("args ").append(sum).append(';')
}

// FILE: none.kt
package none

private suspend fun main() { args.log.append("none ").append(args.later(4)).append(';') }

// FILE: named.kt
package named

import args.log
import args.later

@JvmName("main") suspend fun start(vararg args: String) { log.append("named ").append(later(args.size)) }

// FILE: test.kt
fun run(name: String, vararg args: String) {
    val main = Class.forName(name).getMethod("main", Array<String>::class.java)
    if (!main.isSynthetic || main.returnType != Void.TYPE) throw IllegalStateException("$main")
    main.invoke(null, args)
}

fun box(): String {
    run("args.ArgsKt", "ab", "c")
    run("none.NoneKt")
    run("named.NamedKt", "x", "y", "z")
    return if (args.log.toString() == "args 6;none 8;named 6") "OK" else args.log.toString()
}
