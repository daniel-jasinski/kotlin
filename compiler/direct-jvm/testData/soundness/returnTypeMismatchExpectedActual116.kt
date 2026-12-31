// K2: return type mismatch: expected 'MutableList<T (of fun <T> i)>', actual 'MutableList<T (of fun <T> i) & Any>'.
val <Q> List<Q>.jj: MutableList<Q> get() = TODO()
fun <T> h(l: List<T & Any>): MutableList<T> = l.jj
fun <T> i(l: MutableList<T & Any>): MutableList<T> = l.kk
val <Q> MutableList<Q>.kk: MutableList<Q> get() = TODO()
