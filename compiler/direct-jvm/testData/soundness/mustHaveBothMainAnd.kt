// K2: 'if' must have both main and 'else' branches when used as an expression.
fun f(b: Boolean, c: Boolean): Any { b && return 1; val x = if (b) { if (c) println() } else 1; return x }
