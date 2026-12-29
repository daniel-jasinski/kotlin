// K2: argument type mismatch: actual type is 'Int', but 'String' was expected.
fun f(n: Int) { var c: Any = 1; c = "x"; val r = mutableListOf(c); r.add(1) }
