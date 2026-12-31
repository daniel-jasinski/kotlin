import kotlinx.serialization.*

interface A
@Serializable class C(val a: A, val l: List<A>)
