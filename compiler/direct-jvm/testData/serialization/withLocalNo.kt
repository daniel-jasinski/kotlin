import kotlinx.serialization.*
import java.util.Date

class Q
@Serializable class A(@Serializable(Q::class) val s: Date)
