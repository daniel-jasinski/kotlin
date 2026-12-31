// K2: variable 'x' must be initialized.
var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun box(): String { val x: Int; while (c()) { x = 1; break }; return use(x) }
