// K2: 'val' cannot be reassigned.
var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
class A { val x: Int; init { do { x = 1 } while (1 > 2);  } }
fun box(): String { return "" + try { A().x } catch (e: Throwable) { e } }
