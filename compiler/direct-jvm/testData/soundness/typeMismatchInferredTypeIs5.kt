// K2: type mismatch: inferred type is 'N (of fun <N : Long?> test) & Any', but 'Int' was expected.
fun <N : Long?> test(arg: N) { val x = arg ?: 1 }
