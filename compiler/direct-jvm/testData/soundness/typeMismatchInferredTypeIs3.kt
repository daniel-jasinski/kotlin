// K2: type mismatch: inferred type is 'N (of fun <N : Long?> test) & Any', but 'Int' was expected.
fun <D> m(arg: D?): D = TODO()
fun <N : Long?> test(arg: N) { m(arg) ?: 1 }
