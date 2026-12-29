// K2: argument type mismatch: actual type is 'suspend (Int) -> Any', but 'suspend (Int) -> String' was expected.
fun t(f: suspend (Int) -> String) {}
fun f(g: (Int) -> Any) { t(g) }
