// K2: property must be initialized or be abstract. 'val' cannot be reassigned.
class A(var n: Int) { val x: Int; init { while (run { x = 1; false }) { } } }
fun box() = A(3).x.toString()
