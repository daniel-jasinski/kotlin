import kotlinx.serialization.*

@Serializable class A(val a: Int) { companion object { fun serializer(): KSerializer<A> = TODO() } }
