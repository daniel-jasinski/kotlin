import kotlinx.serialization.*

@Serializable @JvmInline value class V(@Transient val s: Int = 4)
