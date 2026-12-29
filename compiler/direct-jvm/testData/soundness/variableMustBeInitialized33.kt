// K2: variable 'x' must be initialized.
class K(x: Any, y: Any)
fun t(c: Boolean) { val x: String; K(object { fun f() = x.length }, if (c) { x = ""; "" } else { x = ""; "" }) }
