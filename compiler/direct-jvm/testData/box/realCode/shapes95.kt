// FILE: b1.kt
package b1

fun f(l: java.util.ArrayList<String?>) { l.toArray(arrayOf<String>()) }

// FILE: c4.kt
package c4

open class A { val x: Any = 1
 fun f() { this as I; x.length } }
interface I { val x: String }

// FILE: c5.kt
package c5

open class A { val x: Any = 1 }
fun f(a: A) { a as I; a.x.length }
interface I { val x: String }

// FILE: c6.kt
package c6

open class A { val x: Any = 1 }
fun f(a: A) { a as D; a.x.length }
open class D { val x: String = "" }

// FILE: box.kt
fun box(): String {
    return "OK"
}
