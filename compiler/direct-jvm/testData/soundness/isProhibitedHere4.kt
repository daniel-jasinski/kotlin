// K2: 'return' is prohibited here.
fun f(a: StringBuilder): Int { val x = { a.apply { return 1 } }; x() }
