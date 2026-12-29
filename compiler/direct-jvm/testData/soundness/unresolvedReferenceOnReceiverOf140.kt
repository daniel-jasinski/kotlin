// K2: unresolved reference 'x' on receiver of type 'Comparable<*>'.
interface J { val x: String }
fun f(rhs: J?): String { val r = rhs as Comparable<*>; return r.x }
