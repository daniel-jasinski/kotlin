// K2: 'val' cannot be reassigned.
fun box(): String { var x: Int; val y: Int; var n = 0; val r: Int? = if (n == 0) 4 else null; if (r?.also { y = it } == null) return "a" else { y = 2; return y.toString() }; return "z" }
