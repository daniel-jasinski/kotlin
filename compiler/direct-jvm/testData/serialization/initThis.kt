import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int) { val b = this.a + 1; val c = this.toString().length * 0; val d = hashCode() * 0 }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(2)),
).joinToString()
