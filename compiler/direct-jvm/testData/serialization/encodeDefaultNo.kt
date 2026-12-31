import kotlinx.serialization.*

@Serializable class A(@EncodeDefault val s: Int = 5)
