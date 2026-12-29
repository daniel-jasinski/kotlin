// K2: initializer type mismatch: expected 'MutableList<T (of fun <T> f) & Any>', actual 'MutableList<T (of fun <T> f)>'.
fun <R> b(x: R?): MutableList<R> = mutableListOf()
fun <T> f(t: T?) { val x = b(t); val y: MutableList<T & Any> = x }
