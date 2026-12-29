// K2: type alias with type projection ('in', 'out' or '*') in expanded type in constructor call or supertype position. See https://youtrack.jet...
interface I<T>
typealias P = I<out Number>
class C : P
