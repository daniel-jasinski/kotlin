// K2: return type mismatch: expected 'Int', actual 'Unit'.
fun f() = { while (true) { println() } }
fun g() = run { while (true) { println() } }
fun h(b: Boolean) = { if (b) throw Error(); while (true) { println() } }
fun i() = { do { println() } while (true) }
val j: () -> Int = { while (true) { println() } }
