// K2: variable 'x' must be initialized.
var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun box(): String { val x: Int; if (true || c()) x = 1; return use(x) }
