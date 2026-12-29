// K2: argument type mismatch: actual type is 'Nothing?', but 'Int' was expected.
fun f(x: Nothing?) { b(z = x ?: return, y = x) }
fun b(y: Int, z: Int) {}
