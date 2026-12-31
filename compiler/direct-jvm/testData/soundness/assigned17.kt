// K2: use '||' instead of commas in conditions of 'when' without a subject. variable 'x' must be initialized.
fun box(): String { var x: Int; val y: Int; var n = 0; val r: Int? = if (n == 0) 4 else null; when { n++ < 2, n > 3, run { x = 1; false } -> return "a"; else -> return x.toString() }; return "z" }
