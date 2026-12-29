// K2: type alias with type projection ('in', 'out' or '*') in expanded type in constructor call or supertype position. See https://youtrack.jet...
class Inv<T>(val t: T)
typealias P = Inv<out Number>
fun t() = P(1)
