// K2: return type mismatch: expected 'String', actual 'String?'.
class T(m: MutableMap<String, String>) : MutableMap<String, String> by m
fun f(m: T): String = m.getOrDefault("a", null)
