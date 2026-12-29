// K2: argument type mismatch: actual type is 'Int', but 'Byte' was expected.
fun b(x: Byte) {}
fun t() { b(2.unaryMinus()) }
