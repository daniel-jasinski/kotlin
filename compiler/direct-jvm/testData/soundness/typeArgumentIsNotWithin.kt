// K2: type argument is not within its bounds: type parameter 'T (of class C<T : Number>)' must be subtype of 'Number', but actual: 'String'.
class C<T : Number>
typealias A<T> = C<T>
fun f() = A<String>()
