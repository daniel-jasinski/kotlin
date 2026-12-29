// K2: return type mismatch: expected 'Set<String>', actual 'HashSet<Nothing?>'.
fun f(): Set<String> = HashSet(listOf(null))
