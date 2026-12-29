// K2: 'if' must have both main and 'else' branches when used as an expression.
fun f(b: Boolean, c: Boolean) = if (b) { println(1) } else { if (c) println(2) }
