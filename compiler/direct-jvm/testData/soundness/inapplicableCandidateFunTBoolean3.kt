// K2: inapplicable candidate(s): fun t(): Boolean
fun t() = true
fun f() = listOf<() -> Unit>(::t)
