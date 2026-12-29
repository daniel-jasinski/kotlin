// K2: initializer type mismatch: expected 'MutableList<String?>', actual 'MutableList<String>'.
fun <R> g(x: R?): MutableList<R> = TODO()
fun <T> id(x: T): T = x
fun f(a: String?) { val l = g(id(a)); val m: MutableList<String?> = l }
