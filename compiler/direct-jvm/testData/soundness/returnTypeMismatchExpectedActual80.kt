// K2: return type mismatch: expected 'String', actual 'String?'.
fun f(m: Map<String, String>): String = m.getOrDefault("a", null)
