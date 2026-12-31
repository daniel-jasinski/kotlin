// K2: argument type mismatch: actual type is '(Int) -> Int', but '(Int, String) -> Int' was expected.
fun f(b: Boolean) = if (b) { { x: Int, y: String -> x } } else { { x -> x } }
