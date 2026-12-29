// K2: argument type mismatch: actual type is 'String', but 'Int' was expected.
fun <A, B> t(f: suspend (A) -> B, a: A): B = TODO()
fun f(g: (Int) -> String) { val y: String = t(g, "a") }
