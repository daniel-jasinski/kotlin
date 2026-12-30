// K2: return type mismatch: expected 'String', actual 'String?'.
fun f(m: HashMap<String, String>, s: String?): String = m.getOrDefault("a", s)
