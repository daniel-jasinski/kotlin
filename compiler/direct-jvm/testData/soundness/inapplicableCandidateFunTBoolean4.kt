// K2: inapplicable candidate(s): fun t(x: Int = ...): Boolean
fun t(x: Int = 1) = true
fun f(m: MutableMap<String, () -> Boolean>) { m["a"] = ::t }
