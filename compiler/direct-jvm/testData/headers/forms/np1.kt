package forms.np1
fun a(m: MutableMap<String, String>) = m.getOrDefault("a", null)
fun b(m: Map<String, String>) = m.getOrDefault("a", null)
fun c(m: Map<String, String>) = m.getOrDefault("a", "")
fun e(m: HashMap<String, String>) = m.getOrDefault("a", null)
fun g(m: Map<String, String>, s: String?) = m.getOrDefault("a", s)
fun h(m: Map<String, CharSequence>, s: Any) = m.getOrDefault("a", s)
