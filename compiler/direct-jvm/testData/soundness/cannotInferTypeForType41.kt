// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
class Foo
typealias A<T> = Foo
fun f() = A()
