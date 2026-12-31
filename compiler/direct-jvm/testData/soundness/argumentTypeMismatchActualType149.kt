// K2: argument type mismatch: actual type is '(Int) -> Int', but 'Int' was expected.
fun f(b: Int): Int = when (b) { 1 -> { x: Int -> x + 1 }; 2 -> { x: Any -> x.hashCode() }; else -> { x -> x.hashCode() } }
