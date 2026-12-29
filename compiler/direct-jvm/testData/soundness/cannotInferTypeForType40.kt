// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> m(f: (T) -> Int) = 1
fun z(x: Int) = 1
fun z(x: String) = 1
val p = m(::z)
