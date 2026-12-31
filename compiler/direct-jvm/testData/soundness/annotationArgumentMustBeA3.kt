// K2: annotation argument must be a compile-time constant.
annotation class O(val i: Array<String>)
fun arrayOf(x: String) = 1
class Q { @O(arrayOf("a")) fun f() = 1 }
