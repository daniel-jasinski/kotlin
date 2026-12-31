package forms.pi7
open class C { private class X; protected fun m(): Int = 1; protected inline fun <R> w(b: () -> R): R { m(); return b() } }
class D : C() { fun f() = w { m() } }
