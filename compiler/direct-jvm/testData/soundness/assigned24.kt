// K2: variable 'x' must be initialized.
fun box(): String { var x: Int; var n = 0; val r = 0; if (!(!(n++ >= 2 && r.also { x = it } == 0))) return x.toString(); return "c" }
