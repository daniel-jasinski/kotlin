// K2: 2 type arguments expected. Use 'B<*, *>' if you do not intend to pass type arguments.
open class A<T> { fun f() = (this as? B)?.z() }
class B<T, S> : A<T>() { fun z() = 1 }
