import kotlinx.serialization.*

open class B(val b: Int) { private constructor() : this(9) }
@Serializable class A(val a: Int) : B(1)
