// A class needs its bridges although a library superclass has methods with the same signatures.
// MODULE: lib
// FILE: lib.kt
interface I<T> {
    fun a(x: T & Any): String = "I"
    fun b(x: T): String = "I"
}
abstract class C<T> : I<T>
abstract class D<T> {
    open fun a(x: T & Any): String = "D"
    open fun b(x: T): String = "D"
}
abstract class V<P, R> { open fun a(x: String, p: P): R = TODO() }
abstract class W : V<Unit, Unit>() {
    var last = "W"
    override fun a(x: String, p: Unit) {}
}

fun <T> viaInterface(i: I<T>, x: T & Any) = i.a(x) + i.b(x)
fun <T> viaClass(d: D<T>, x: T & Any) = d.a(x) + d.b(x)
fun <P, R> viaSuper(v: V<P, R>, p: P) { v.a("", p) }

// MODULE: main(lib)
// FILE: main.kt
class UC : C<String>() {
    override fun a(x: String) = "c$x"
    override fun b(x: String) = "d$x"
}
class UD : D<String>() {
    override fun a(x: String) = "e$x"
    override fun b(x: String) = "f$x"
}
class UW : W() { override fun a(x: String, p: Unit) { last = "UW" } }

fun box(): String {
    val c = viaInterface(UC(), "1")
    if (c != "c1d1") return "interface: $c"
    val d = viaClass(UD(), "2")
    if (d != "e2f2") return "class: $d"
    val w = UW()
    viaSuper(w, Unit)
    if (w.last != "UW") return "superclass of a superclass: ${w.last}"
    return "OK"
}
