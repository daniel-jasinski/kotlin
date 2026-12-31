// K2: variable 'x' must be initialized.
fun box(): String { var x: Int; var n = 0; val r = 0; if (n++ < 2 || run { x = 1; false }) return x.toString(); return "b" }
