package forms.chaosJ
val j: () -> Any = { while (true) { println() } }
fun <T> r(f: () -> T): T = f()
fun q() = r { while (true) { } }
fun q2() = r<Any> { while (true) { } }
fun q3(): Unit = r { while (true) { } }
