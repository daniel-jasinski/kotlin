// K2: argument type mismatch: actual type is '(String, ??? (Unknown type for value parameter b)) -> Int', but '(Str
fun f(g: ((String) -> Int)?) = g ?: { a, b -> 1 }
