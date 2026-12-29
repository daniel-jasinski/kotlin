// K2: value class cannot have properties with backing fields.
@JvmInline value class A(val x: Int) { var y: Int = 1
 get() = field }
