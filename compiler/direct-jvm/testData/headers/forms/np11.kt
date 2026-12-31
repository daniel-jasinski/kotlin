package forms.np11
fun i(m: Map<String?, String?>, c: String) = m.getOrDefault(c, "")
fun j(m: Map<String?, String?>, c: String) = m.getOrDefault(c, null)
fun k(m: Map<String?, String?>, c: String) = m.getOrDefault(null, null)
