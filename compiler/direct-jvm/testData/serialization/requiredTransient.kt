import kotlinx.serialization.*

@Serializable class A(@Required @Transient val s: Int = 5)
