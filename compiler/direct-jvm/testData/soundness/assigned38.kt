// K2: 'val' cannot be reassigned.
fun box(): String { val x: Int; val y: Int; var n = 0; val r: Int? = if (n == 0) 4 else null; when (n) { 1, run { x = 1; 3 } -> return "a"; else -> { x = 2 } }; return "z" }
