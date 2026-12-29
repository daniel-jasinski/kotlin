// K2: assignment type mismatch: actual type is 'Int', but 'Unit' was expected.
var u: Unit = Unit
fun max(x: Int) { u = if (x == 1) { 2 } else { 3 } }
