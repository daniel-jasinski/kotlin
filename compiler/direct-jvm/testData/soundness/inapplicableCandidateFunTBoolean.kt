// K2: inapplicable candidate(s): fun t(): Boolean
fun t() = true
fun <T> id(x: T) = x
fun f() = id<() -> Unit>(::t)
fun box(): String { f()(); return "OK" }
