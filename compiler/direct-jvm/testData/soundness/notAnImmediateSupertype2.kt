// K2: not an immediate supertype.
interface B<T> { fun f() = true }
class C : B<Int> { fun test() { super<B<in Int>>.f() } }
