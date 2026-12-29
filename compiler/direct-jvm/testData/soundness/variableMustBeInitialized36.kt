// K2: variable 'k' must be initialized.
class D(val s: String) { operator fun getValue(r: String, p: Any) = r + s }
object H { val ok = "O".k; val String.k by D("K") }
