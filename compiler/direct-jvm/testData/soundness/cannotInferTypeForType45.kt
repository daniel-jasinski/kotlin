// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
class C<T>(val a: T)
typealias A = C<String>
fun f(l: List<String>) = l.map(::A)
fun g(l: List<Int>) = l.map(::A)
