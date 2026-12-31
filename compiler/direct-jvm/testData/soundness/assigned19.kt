// K2: use '||' instead of commas in conditions of 'when' without a subject. 'val' cannot be reassigned.
fun box(): String { val x: Int; val y: Int; var n = 0; val r: Int? = if (n == 0) 4 else null; when { n++ < 2, run { x = 1; false } -> return "a"; else -> { x = 2 } }; return "z" }
