// FILE: a1.kt
package a1

fun foo(x: Cloneable) = x
fun box(): String { foo(arrayOf("")); foo(intArrayOf()); arrayOf("").clone(); val b: ByteArray = byteArrayOf(1).clone(); val s: Array<String> = arrayOf("OK").clone(); if (b[0] != 1.toByte()) return "no"; return s[0] }

// FILE: a2.kt
package a2

import java.io.*
class Foo(val prop: String) { fun method() {} }
fun f(oos: ObjectOutputStream) { oos.writeObject(Foo::prop); oos.writeObject(Foo::method); oos.writeObject(::Foo) }

// FILE: a3.kt
package a3

class Tree(val left: Tree?, val right: Tree?)
val treeDepth = DeepRecursiveFunction<Tree?, Int> { t -> if (t == null) 0 else maxOf(callRecursive(t.left), callRecursive(t.right)) + 1 }
fun box(): String { val d = treeDepth(Tree(Tree(null, null), null)); return if (d == 2) "OK" else "no$d" }

// FILE: a6.kt
package a6

open class A { protected fun foo() = "OK"; protected val x = 1 }
class B { companion object : A(); fun bar() = foo(); fun l() = { foo() + x }() }
fun box() = if (B().l() == "OK1") B().bar() else "no"

// FILE: a8.kt
package a8

abstract class Base { fun foo(): String = when (this) { is Derived -> baz(); else -> "fail 1" }
    abstract fun bar(): String
    private fun Derived.baz(): String = bar() + k }
class Derived : Base() { override fun bar(): String = "O"; val k: String get() = "K" }
fun box(): String = Derived().foo()

// FILE: a9.kt
package a9

fun f(): Any { val t = java.lang.Thread.State.valueOf("NEW"); val d = DeprecationLevel.valueOf("ERROR"); return listOf(t, d, DeprecationLevel.values().size, enumValueOf<DeprecationLevel>("ERROR")) }
fun box() = if (f().toString() == "[NEW, ERROR, 3, ERROR]") "OK" else f().toString()

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a3.box().let { if (it != "OK") return "a3: $it" }
    a6.box().let { if (it != "OK") return "a6: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    return "OK"
}
