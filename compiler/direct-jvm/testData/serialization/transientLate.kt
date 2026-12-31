import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int) { @Transient lateinit var x: String }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
