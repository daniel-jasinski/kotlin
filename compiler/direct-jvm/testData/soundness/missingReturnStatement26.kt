// K2: missing return statement.
fun f(a: StringBuilder): Int { val x = { a.apply { return@apply } }; x() }
