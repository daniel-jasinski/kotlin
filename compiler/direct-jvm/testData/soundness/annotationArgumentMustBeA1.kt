// K2: annotation argument must be a compile-time constant.
annotation class O(val i: Array<String>)
class Q(val arrayOf: (String) -> Int) { @O(arrayOf("a")) fun f() = 1 }
