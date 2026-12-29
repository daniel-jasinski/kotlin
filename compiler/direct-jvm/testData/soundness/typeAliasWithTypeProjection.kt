// K2: type alias with type projection ('in', 'out' or '*') in expanded type in constructor call or supertype position. See https://youtrack.jet...
class C<T>(val a: T)
typealias A = C<out Any>
fun f() = A("")
