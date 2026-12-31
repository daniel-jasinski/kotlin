// K2: property must be initialized or be abstract. class A { val x: Int; init { while (true) { x = 1; if (c()) println(x) else throw Exception() } } } 'val' cannot be
var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
class A { val x: Int; init { while (true) { x = 1; if (c()) println(x) else throw Exception() } } }
fun box(): String { return "" + try { A().x } catch (e: Throwable) { e } }
