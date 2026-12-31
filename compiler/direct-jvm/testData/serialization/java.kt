import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val x: java.util.ArrayList<Int>, val y: java.util.HashSet<String>?, val t: java.util.concurrent.TimeUnit)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(arrayListOf(1), null, java.util.concurrent.TimeUnit.DAYS)),
).joinToString()
