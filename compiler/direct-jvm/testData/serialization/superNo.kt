import kotlinx.serialization.*

open class B(val b: Int)
@Serializable class A(val a: Int) : B(1)
