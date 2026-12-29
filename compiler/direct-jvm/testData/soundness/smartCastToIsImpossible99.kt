// K2: smart cast to 'String' is impossible, because 'p' is a local variable that is mutated in a capturing closure.
inline fun two(a: () -> Unit, b: () -> Unit) { a(); b() }
fun t(x: String?) { var p = x; if (p != null) two({ p = null }, { val q = { p.length } }) }
