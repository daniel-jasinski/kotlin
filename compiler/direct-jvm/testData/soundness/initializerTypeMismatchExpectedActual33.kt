// K2: initializer type mismatch: expected 'Two<String, Int>', actual 'Two<Int, String>'.
class Two<T, D>(val a: T, val b: D)
typealias Turned<A, B> = Two<B, A>
val t: Two<String, Int> = Turned(1, "x")
