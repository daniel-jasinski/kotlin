package forms.pi3
open class C { protected var p: String? = ""; internal inline fun <R> w(b: () -> R): R { p = "x"; return b() } }
fun f(c: C) = c.w { 1 }
