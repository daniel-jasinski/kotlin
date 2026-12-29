// K2: return type mismatch: expected 'Set<String>', actual 'HashSet<Nothing?>'.
fun f(l: List<String?>): Set<String> = java.util.HashSet(listOf(null))
