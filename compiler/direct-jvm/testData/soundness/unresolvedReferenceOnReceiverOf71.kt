// K2: unresolved reference 'nope' on receiver of type 'P'.
class P(val x: Int)
fun box(): String { (val _ = nope) = P(1); return "OK" }
