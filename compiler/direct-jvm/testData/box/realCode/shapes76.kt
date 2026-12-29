// FILE: a8.kt
package a8

class A1
class B { fun f() { with1 { } } ; fun with1(a: A1?.() -> Unit) { null.a() } }

// FILE: b9.kt
package b9

class D<T>
operator fun <T> D<T>.getValue(t: Any?, p: kotlin.reflect.KProperty<*>): T = TODO()
fun <T> c(f: () -> T): D<T> = D()
class E { val b: () -> String by c { return@c { "s" } } }

// FILE: box.kt
fun box(): String {
    return "OK"
}
