// K2: annotation argument must be a compile-time constant.
annotation class O(val i: Array<String>)
object K { @O(arrayOf("a")) fun f() = 1; fun arrayOf(x: String) = 1 }
