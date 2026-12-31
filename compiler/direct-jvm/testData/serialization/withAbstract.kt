import kotlinx.serialization.*
import java.util.Date

abstract class Q : KSerializer<Date>
@Serializable class A(@Serializable(Q::class) val s: Date)
