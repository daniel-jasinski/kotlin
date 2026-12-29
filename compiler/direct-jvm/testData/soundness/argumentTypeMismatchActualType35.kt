// K2: argument type mismatch: actual type is 'Int', but 'Unit' was expected.
fun g(u: Unit) {}
fun max(x: Int) { g(if (x == 1) { 2 } else { 3 }) }
