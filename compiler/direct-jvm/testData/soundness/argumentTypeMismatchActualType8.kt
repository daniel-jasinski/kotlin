// K2: argument type mismatch: actual type is '(Int, Int) -> String', but 'suspend (Int) -> String' was expected.
fun t(f: suspend (Int) -> String) {}
fun f(g: (Int, Int) -> String) { t(g) }
