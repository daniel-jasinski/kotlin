package forms.np12
fun i(m: Map<String, List<String>>, c: String) = m.getOrDefault(c, emptyList())
fun i2(m: MutableMap<String, List<String>>, c: String) = m.getOrDefault(c, emptyList()) + 1
