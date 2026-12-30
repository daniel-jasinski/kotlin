// K2: property must be initialized or be abstract.
class A(n: Int) { val w: Int
init { listOf(1).forEach { w = 1 } } }
