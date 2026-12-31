import kotlinx.serialization.*

@Serializable open class P(val a: Int = 3)
class Q : P()
@Serializable class C(val q: Q)
