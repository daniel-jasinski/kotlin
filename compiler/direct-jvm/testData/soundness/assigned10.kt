// K2: 'val' cannot be reassigned.
var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun box(): String { val x: Int; while (true) { while (true) { x = 1; break }; if (c()) break }; return use(x) }
