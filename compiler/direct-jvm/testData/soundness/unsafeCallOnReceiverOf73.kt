// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
inline fun two(a: () -> Unit, b: () -> Unit) { a(); b() }
fun t(x: String?) { var p = x; if (p != null) { two({ p = "a" }, { }); p.length } }
