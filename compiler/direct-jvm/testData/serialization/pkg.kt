import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val x: Int) { @Serializable class N(val y: A) { @Serializable object K } }

fun box(): String = listOf(
    roundTrip(A.N.serializer(), A.N(A(1))),
    roundTrip(A.N.K.serializer(), A.N.K),
).joinToString()
