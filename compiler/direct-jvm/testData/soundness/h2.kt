// K2: value class cannot have properties with backing fields.
interface I { val y: Int }
@JvmInline value class A(val x: Int) : I { override val y = 1 }
