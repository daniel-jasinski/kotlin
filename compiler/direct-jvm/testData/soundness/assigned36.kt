// K2: variable 'x' must be initialized.
fun box(): String { var x: Int; val y: Int; var n = 0; val r: Int? = if (n == 0) 4 else null; if (r?.also { x = it } != null) return x.toString() else return "a"; return "z" }
