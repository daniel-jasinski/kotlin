// K2: return type mismatch: expected 'Set<String>', actual 'HashSet<String?>'.
fun <E> hs(c: Collection<E>): HashSet<E> = HashSet(c)
fun f(l: List<String?>): Set<String> = hs(l)
