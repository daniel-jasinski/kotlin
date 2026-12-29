// K2: unresolved label.
interface B<T> { fun f() = 1 }
open class A(x: Int)
fun f() { object : B<Int> { inner class L : A(super<B<Int>>@f.f()) } }
