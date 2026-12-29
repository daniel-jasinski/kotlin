// WITH_STDLIB
// FILE: a.kt
package a

open class Writer {
    protected val out = StringBuilder()
    protected var depth = 0
    protected inline fun nested(body: () -> Unit) { depth++; body(); depth-- }
    protected fun mark() { out.append("x").append(depth) }
    protected inline fun list(name: String, body: () -> Unit) { mark(); out.append("($name"); nested { body() }; out.append(")") }
    override fun toString() = out.toString()
}

// FILE: b.kt
package b

import a.Writer

class Tree : Writer() {
    fun write(): Tree {
        list("a") { mark(); list("b") { mark() } }
        val later = { list("c") { mark() } }
        later()
        object { fun go() = list("d") { mark() } }.go()
        return this
    }
}

fun box(): String {
    val s = Tree().write().toString()
    return if (s == "x0(ax1x1(bx2))x0(cx1)x0(dx1)") "OK" else s
}
