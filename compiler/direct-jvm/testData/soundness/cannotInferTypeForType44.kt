// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
class C<T : Number>(x: List<T>)
typealias A<T> = C<T>
fun f(x: List<Any>) = A(x)
