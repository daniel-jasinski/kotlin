import kotlinx.serialization.*

enum class E { @SerialName("B") A, B }
@Serializable class C(val e: E)
