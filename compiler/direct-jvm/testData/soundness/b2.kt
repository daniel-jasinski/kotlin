// K2: value class cannot have properties with backing fields.
@JvmInline value class A(val x: Int) { lateinit var y: String }
