import kotlinx.serialization.*
import java.util.Date

annotation class Serializable
@Serializable class A(val x: Date)
