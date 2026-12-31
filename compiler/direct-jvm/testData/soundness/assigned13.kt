// K2: variable 'x' must be initialized.
fun box(): String { val x: Int; if (true || return "q") x = 1; return x.toString() }
