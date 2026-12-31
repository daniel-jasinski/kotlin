// K2: unresolved reference 'it'.
fun f(g: ((String) -> Int)?): Int { val h: Any = g ?: { it.length }; return h.hashCode() }
