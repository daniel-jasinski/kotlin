// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> w(g: (T) -> T, h: (T) -> Int): T = TODO()
fun f() = w({ "" }, { it.length })
