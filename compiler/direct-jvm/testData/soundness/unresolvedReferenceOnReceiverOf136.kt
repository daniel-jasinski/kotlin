// K2: unresolved reference 'x' on receiver of type 'Comparable<*>'.
interface J { val x: String }
fun f(rhs: Any): String { if (rhs !is J) return ""; val r = rhs as Comparable<*>; return r.x }
