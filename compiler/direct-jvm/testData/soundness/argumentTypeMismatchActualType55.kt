// K2: argument type mismatch: actual type is 'Int?', but 'Int' was expected.
fun b(y: Int, z: Int) {}
fun f(x: Int?) { b(return, x) }
