// K2: syntax error: Unexpected tokens (use ';' to separate expressions on the same line).
fun m(z: Int): Int { tailrec fun q(n: Int): Int = if (n == 0) 1 else q(n - 1); return q(1) }
