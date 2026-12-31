// K2: unresolved reference 'it'.
fun f(g: ((String) -> Int)?): Any = g ?: { it.length }
