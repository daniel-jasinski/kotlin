// FILE: a1.kt
package a1

fun <R> b(x: R?): MutableList<R> = mutableListOf()
fun <T> f(t: T): MutableList<T> = b(t)

// FILE: a2.kt
package a2

fun <R> b(x: R?): MutableList<R> = mutableListOf()
fun <T> f(t: T): MutableList<T & Any> = b(t)

// FILE: a3.kt
package a3

fun <R> b(x: R?): MutableList<R> = mutableListOf()
fun <T> f(t: T) { val x = b(t); val y: MutableList<T> = x }

// FILE: a5.kt
package a5

fun <R> b(x: R?): List<R> = mutableListOf()
fun <T> f(t: T) { val x = b(t); val y: List<T & Any> = x }

// FILE: a6.kt
package a6

fun <R : Any> b(x: R?): MutableList<R> = mutableListOf()
fun <T> f(t: T) { val x = b(t); val y: List<T & Any> = x }

// FILE: a7.kt
package a7

fun <R : Any> b(x: R?): MutableList<R> = mutableListOf()
fun <T> f(t: T): MutableList<T & Any> = b(t)

// FILE: a9.kt
package a9

fun <R> b(x: R?): R = x!!
fun <T> f(t: T): T & Any = b(t)

// FILE: b1.kt
package b1

fun <R> b(x: R?): R = x!!
fun <T> f(t: T?): T & Any = b(t)

// FILE: b2.kt
package b2

fun <R> b(x: R?): MutableList<R> = mutableListOf()
fun <T> f(t: T?) { val x = b(t); val y: MutableList<T> = x }

// FILE: b3.kt
package b3

fun <T, R : Any, C : MutableCollection<in R>> Iterable<T>.mto(d: C, f: (T) -> R?): C { forEach { e -> f(e)?.let { d.add(it) } }; return d }
fun <T> f(t: List<T>) { val x = t.mto(ArrayList<T>()) { it }; val y: MutableList<T> = x }

// FILE: b4.kt
package b4

fun <T, R : Any, C : MutableCollection<in R>> Iterable<T>.mto(d: C, f: (T) -> R?): C { forEach { e -> f(e)?.let { d.add(it) } }; return d }
fun <T> f(t: List<T>) { val x: List<T & Any> = t.mto(ArrayList()) { it } }

// FILE: b5.kt
package b5

fun <T> f(t: List<T?>) { val x: List<T> = t.mapNotNull { it }; val y: List<T & Any> = t.filterNotNull() }

// FILE: b6.kt
package b6

class Box<T>(val x: T?)
fun <T> f(t: T) { val x: Box<T> = Box(t) }
fun <T> g(t: T) { val x = Box(t); val y: Box<T> = x }

// FILE: b7.kt
package b7

class Box<T : Any>(val x: T?)
fun <T> f(t: T) { val x: Box<T & Any> = Box(t) }
fun <T> g(t: T) { val x = Box(t); val y: Box<T & Any> = x }

// FILE: b8.kt
package b8

class Box<T : Any>(val x: T?)
fun <T> g(t: T?) { val x = Box(t); val y: Box<T & Any> = x }

// FILE: box.kt
fun box(): String {
    return "OK"
}
