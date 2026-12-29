// K2: inapplicable candidate(s): fun t(): Boolean
fun t() = true
class G<T>(val x: T)
fun f() = G<() -> Unit>(::t)
