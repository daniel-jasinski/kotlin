package forms.chaosH
fun f() = { while (true) { println() } }
fun g() = run { while (true) { println() } }
fun h(b: Boolean) = { if (b) throw Error(); while (true) { println() } }
fun i() = { do { println() } while (true) }
