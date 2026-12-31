// K2: property must be initialized or be abstract.
var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
class A { val x: Int; init { do { if (c()) { x = 1; break } } while (c());  } }
fun box(): String { return "" + try { A().x } catch (e: Throwable) { e } }
