// K2: return type mismatch: expected 'Set<String>', actual 'HashSet<String?>'.
fun f(l: List<String?>): Set<String> = java.util.HashSet(l)
