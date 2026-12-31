// K2: the type of a receiver hasn't been inferred yet. Specify type argument for generic parameter 'S' of 'w' expli
class M<I>(val v: I)
fun <T, S> w(g: (T) -> S, h: (M<T>) -> Unit, i: (M<S>) -> Unit): S = TODO()
fun k(s: M<String>) = 1
fun f() = w({ it.length }, { a -> k(a) }, { b -> b.v + 1 })
