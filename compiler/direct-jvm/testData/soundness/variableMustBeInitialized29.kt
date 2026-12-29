// K2: variable 'x' must be initialized.
fun later(x: () -> Unit, y: Any) { x() }
fun t(c: Boolean) { val x: String; later({ x.length }, run { x = ""; "" }) }
