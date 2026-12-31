import kotlinx.serialization.*

@JvmInline value class V(val s: Int)
@Serializable class A(val v: V)
