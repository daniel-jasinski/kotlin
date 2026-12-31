import kotlinx.serialization.*

@Serializable open class P<T>(private val a: T)
@Serializable class Q(val c: Int) : P<String>("q")
