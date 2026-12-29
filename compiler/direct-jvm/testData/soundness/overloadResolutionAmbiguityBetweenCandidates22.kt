// K2: overload resolution ambiguity between candidates:
class C<T> { constructor(a: T); constructor(b: String) }
typealias A = C<String>
fun f() = A("")
