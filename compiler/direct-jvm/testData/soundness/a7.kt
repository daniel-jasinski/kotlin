// K2: syntax error: Unexpected tokens (use ';' to separate expressions on the same line).
fun go(f: () -> Any?) {}
fun f() { go { fun l(x: Int = 1): Int = x; l() + l(2) } }
