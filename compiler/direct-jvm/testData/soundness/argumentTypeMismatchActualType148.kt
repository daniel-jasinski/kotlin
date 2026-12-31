// K2: argument type mismatch: actual type is '(Int) -> Int', but 'Int' was expected.
fun f(b: Boolean): Int = if (b) { { x: Int -> x + 1 } } else { { x -> x.toString() } }
