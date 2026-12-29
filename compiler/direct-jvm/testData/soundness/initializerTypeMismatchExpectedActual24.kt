// K2: initializer type mismatch: expected 'Array<Any>', actual 'Array<String>'.
fun f(n: Int) { var c: Any = 1; c = "x"; val r = arrayOf(c); val s: Array<Any> = r }
