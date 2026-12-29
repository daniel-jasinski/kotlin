// K2: unresolved reference 'x' on receiver of type 'Any'.
interface J { val x: String }
fun f(rhs: J): String { val r: Any = rhs; return r.x }
fun box() = f(object : J { override val x = "OK" })
