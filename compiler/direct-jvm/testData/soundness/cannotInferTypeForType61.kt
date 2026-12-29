// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
interface A<T>
fun <T> foo(b: A<T>) = b
fun <T> test(a: A<T>) { if (a !is Any) { foo(a) } }
