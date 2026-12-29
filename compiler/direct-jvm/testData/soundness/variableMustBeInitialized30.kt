// K2: variable 'x' must be initialized.
fun later(x: () -> Unit, y: Any) = 1
fun t(c: Boolean) { val x: String; later({ later({ x.length }, 1) }, if (c) { x = ""; "" } else { x = ""; "" }) }
