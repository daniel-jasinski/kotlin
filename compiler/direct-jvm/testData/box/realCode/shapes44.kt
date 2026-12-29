// FILE: a1.kt
package a1

fun f(): Unit = with(1) { toString() }

// FILE: a2.kt
package a2

fun f(): Unit = with(1) { toString(); 3 }

// FILE: a3.kt
package a3

fun f(): Unit = 1.let { x -> if (x == 2) 5 else 6 }

// FILE: a4.kt
package a4

fun f(): Unit = java.lang.StringBuilder().run { append("a") }

// FILE: a5.kt
package a5

fun f(a: Appendable): Unit = a.run { append("a") }

// FILE: a6.kt
package a6

fun f(a: Appendable): Unit = a.run { append("a"); this }

// FILE: a8.kt
package a8

fun f(a: Appendable): Unit = a.run { if (this == a) return@run; append("a") }

// FILE: box.kt
fun box(): String {
    return "OK"
}
