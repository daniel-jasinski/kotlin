// K2: not an immediate supertype.
interface B<T> { fun f() = true }
open class A(b: Boolean)
class C : B<Int> { fun test() { class L : A(super<B<in Int>>.f()) } }
