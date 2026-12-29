// K2: unresolved reference 'inc' on receiver of type 'Any'.
fun f(x: Any) { var c: Any = x; c = if (x is Int) "a" else "b"; c.length; c = x; c.hashCode(); var d: Any = 1; d.inc() }
