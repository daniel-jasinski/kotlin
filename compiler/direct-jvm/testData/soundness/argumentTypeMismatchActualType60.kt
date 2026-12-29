// K2: argument type mismatch: actual type is 'Array<Int>', but 'IntArray' was expected.
fun f(x: IntArray) {}
fun t() { f([1, 2]) }
