import kotlinx.serialization.*

@Serializable class A(@get:SerialName("q") val x: Int)
