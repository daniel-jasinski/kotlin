// K2: argument type mismatch: actual type is '() -> Int', but '(String) -> Int' was expected.
fun f(g: ((String) -> Int)?) = g ?: { -> 1 }
