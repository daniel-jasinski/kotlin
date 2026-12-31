package forms.pi4
open class B { protected val p: String? = ""; protected fun m() = 1 }
class C : B() { internal inline fun <R> w(b: () -> R): R { p?.length; m(); return b() } }
fun f(c: C) = c.w { 1 }
