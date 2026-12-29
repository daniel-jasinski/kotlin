// K2: value class cannot have properties with backing fields.
@JvmInline value class A(val x: Int) { val y = 1 }
