// K2: variable 'x' must be initialized.
class K(x: () -> Unit, y: Any)
fun t(c: Boolean) { val x: String; K({ x.length }, if (c) { x = ""; "" } else { x = ""; "" }) }
