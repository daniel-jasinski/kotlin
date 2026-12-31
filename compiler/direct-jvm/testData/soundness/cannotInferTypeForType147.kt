// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
class M<I>(val v: I)
fun <T> w(g: (T) -> Int, h: (M<T>) -> Unit): T = TODO()
fun f() = w({ it.length }, { })
