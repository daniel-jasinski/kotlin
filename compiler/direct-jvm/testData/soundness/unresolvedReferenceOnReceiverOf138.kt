// K2: unresolved reference 'x' on receiver of type 'Comparable<*>'.
interface J { val x: String }
fun f(rhs: Any): String { rhs as J; return (rhs as Comparable<*>).x }
