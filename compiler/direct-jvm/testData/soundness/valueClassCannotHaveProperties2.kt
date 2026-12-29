// K2: value class cannot have properties with backing fields.
@JvmInline value class V(val x: Int) { lateinit var z: String }
