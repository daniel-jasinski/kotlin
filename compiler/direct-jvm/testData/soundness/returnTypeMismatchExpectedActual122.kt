// K2: return type mismatch: expected 'Int', actual '(Int) -> Any'.
fun f(b: Boolean): Int { val c = if (b) { { x: Int -> println(x) } } else { { x -> x } }; return c }
