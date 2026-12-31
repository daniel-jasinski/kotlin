// K2: missing return statement.
var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun box(): String { while (true || c()) { return "" } }
