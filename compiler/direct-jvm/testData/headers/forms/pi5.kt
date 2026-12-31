package forms.pi5
open class B { protected val p: String? = ""; protected fun m() = 1 }
class C : B() { private inline fun <R> w(b: () -> R): R { p?.length; m(); return b() } ; fun g() = w { object { val q = p; val z = m() } } }
