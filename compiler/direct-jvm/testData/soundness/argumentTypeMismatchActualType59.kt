// K2: argument type mismatch: actual type is 'String', but 'Array<out String>' was expected.
fun f(vararg s: String) = s.size
fun t() = f(s = "a")
