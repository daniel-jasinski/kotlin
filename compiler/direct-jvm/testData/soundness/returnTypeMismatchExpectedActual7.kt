// K2: return type mismatch: expected 'Set<String>', actual 'MutableSet<Nothing?>'.
fun <E> hs(vararg c: E): MutableSet<E> = TODO()
fun f(): Set<String> = hs(null)
