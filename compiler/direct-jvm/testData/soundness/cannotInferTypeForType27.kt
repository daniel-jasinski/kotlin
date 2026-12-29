// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
class In<in T>; fun <T> mk(): In<T> = TODO()
fun f(): Any? = mk()
