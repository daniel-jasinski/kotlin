// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> w(h: (T) -> Int, g: (T) -> T): T = TODO()
fun f() = w({ it.length }, { "" })
