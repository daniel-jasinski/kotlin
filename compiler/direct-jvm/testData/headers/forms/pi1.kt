package forms.pi1
open class C { protected val p: String? = ""; protected fun m() = 1; internal inline fun <R> w(b: () -> R): R { p?.length; m(); return b() } }
fun f(c: C) = c.w { 1 }
