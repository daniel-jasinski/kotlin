// K2: argument type mismatch: actual type is 'Int', but 'UInt' was expected.
fun <T> g(x: MutableList<T>, y: T): T = y
fun f(x: MutableList<UInt>) = g(x, 1)
