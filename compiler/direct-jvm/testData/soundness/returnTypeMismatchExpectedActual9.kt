// K2: return type mismatch: expected 'Set<String>', actual 'Set<Nothing?>'.
fun <E> hs(c: Collection<E>): Set<E> = TODO()
fun f(): Set<String> = hs(listOf(null))
