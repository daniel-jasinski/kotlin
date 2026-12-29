// K2: 'val' cannot be reassigned.
fun foo(x: String?): Int { val y: Int; while (true) { y = 1; if (x == null) return y }; return y }
