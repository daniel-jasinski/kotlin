// K2: unsafe call on receiver of nullable type 'A1?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
interface A1 { val z: Int get() = 1; fun y() = 1 }
fun with1(a: A1?.() -> Unit) { a(object : A1 {}) }
fun f() { with1 { y() } }
