// K2: 2 type arguments expected. Use 'B<*, *>' if you do not intend to pass type arguments.
open class A<T>; class B<T, S> : A<T>()
fun f(x: A<String>) = x is B
