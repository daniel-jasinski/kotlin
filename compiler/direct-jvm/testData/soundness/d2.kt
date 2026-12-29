// K2: value class cannot have properties with backing fields.
@JvmInline value class A(val x: Int) { val y: Int; init { y = 1 } }
