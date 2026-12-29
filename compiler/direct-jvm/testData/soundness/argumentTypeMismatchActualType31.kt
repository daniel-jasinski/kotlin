// K2: argument type mismatch: actual type is 'Boolean', but 'Unit' was expected.
fun g(u: Unit) {}
fun f(m: MutableList<Int>): Unit = g(synchronized(m) { m.add(1) })
