// K2: 'val' cannot be reassigned.
var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun box(): String { val x: Int; do { x = 1 } while (1 > 2); return use(2) }
