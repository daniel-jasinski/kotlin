// K2: Unexpected tokens (use ';' to separate expressions on the same line).
annotation class O(val i: Array<String>)
fun q() { fun arrayOf(x: String) = 1; @O(arrayOf("a")) fun f() = 1 }
