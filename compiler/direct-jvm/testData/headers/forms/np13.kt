package forms.np13
fun i(m: Map<String, () -> Int>, c: String) = m.getOrDefault(c, { 1 })
