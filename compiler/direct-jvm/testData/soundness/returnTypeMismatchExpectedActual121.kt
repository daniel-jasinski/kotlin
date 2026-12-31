// K2: return type mismatch: expected 'Int', actual '(StringBuilder) -> Any!'.
fun f(b: Boolean): Int { val c = if (b) { { x: StringBuilder -> x.setLength(1); x.append("") } } else { { x -> x.setLength(1) } }; return c }
