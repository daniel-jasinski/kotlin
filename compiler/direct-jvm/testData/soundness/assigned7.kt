// K2: 'val' cannot be reassigned. class A { val x: Int; init { while (true) { try { x = 1; break } catch (e: Exception) { } }; println(x) } }
var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
class A { val x: Int; init { while (true) { try { x = 1; break } catch (e: Exception) { } }; println(x) } }
fun box(): String { return "" + try { A().x } catch (e: Throwable) { e } }
