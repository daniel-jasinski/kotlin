// K2: return type mismatch: expected 'MutableList<T (of fun <T> i)>', actual 'MutableList<T (of fun <T> i) & Any>'.
fun <T> i(l: MutableList<T & Any>): MutableList<T> = l.kk
val <Q> MutableList<Q>.kk: MutableList<Q> get() = TODO()
