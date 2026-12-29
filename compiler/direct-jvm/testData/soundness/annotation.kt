// K2: redeclaration:
annotation class A { val x = 1 }
annotation class A(val x: Int?)
annotation class A(var x: Int)
annotation class A(x: Int)
annotation class A(val x: Any)
annotation class A(val x: Array<IntArray>)
annotation class A(val x: Array<Int>)
annotation class A(val x: Array<out String>)
annotation class A(val x: A)
annotation class A(val x: Array<A>)
interface I
annotation class A : I
open annotation class A
class C { inner annotation class A }
class C { annotation class A }
@C.A fun f() {}
fun g() = 1
annotation class A(val x: Int = g())
annotation class A(val x: Int) { constructor() : this(1) }
annotation class A(val x: Int) { init { } }
