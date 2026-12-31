// K2: variable 'x' must be initialized.
fun box(): String { var x: Int; var n = 0; val r = 0; while (n++ < 2 || n > 3 || r.also { x = it } == 1) { return x.toString() }; return "q" }
