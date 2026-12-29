// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
class C<T : Number>(val a: T)
typealias A<T> = C<T>
fun f() = A("")
