// K2: cannot access 'val x: Int': it is private in 'P'.
class P(private val x: Int)
fun box(): String { (val _ = x) = P(1); return "OK" }
