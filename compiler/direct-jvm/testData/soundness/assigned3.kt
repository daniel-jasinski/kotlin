// K2: 'val' cannot be reassigned.
var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun box(): String { val x: Int; while (true) { x = c().let { if (it) 1 else 2 }; if (x > 5) continue; break }; return use(x) }
