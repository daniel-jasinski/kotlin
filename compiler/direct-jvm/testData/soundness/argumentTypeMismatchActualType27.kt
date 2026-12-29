// K2: argument type mismatch: actual type is 'Two<Int, String>', but 'Two<String, Int>' was expected.
class Two<T, D>(val a: T, val b: D)
typealias Turned<A, B> = Two<B, A>
fun f(t: Two<String, Int>) {}
fun g() = f(Turned(1, "x"))
