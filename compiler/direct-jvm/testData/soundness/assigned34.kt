// K2: variable 'x' must be initialized.
fun box(): String { var x: Int; var n = 0; val r = 0; when { (n++ < 2 || r.also { x = it } == 1) -> return "d"; else -> return x.toString() } }
