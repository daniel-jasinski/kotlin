// K2: syntax error: Unexpected tokens (use ';' to separate expressions on the same line).
@RequiresOptIn annotation class M
fun f() { @M fun g() = 1; g() }
