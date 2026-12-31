import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

val log = StringBuilder()
fun l(s: String, i: Int): Int { log.append(s); return i }
@Serializable class A(val a: Int = l("a", 1), @Transient val t: Int = l("t", 2), val b: Int = l("b", a)) { @Transient val u = l("u", a + b + t); init { log.append("[").append(a).append(u).append("]") }; val c = l("c", u); private var d = l("d", c); init { d++ }; @Required val e = l("e", d) ; val f get() = d }
@Serializable class L(val x: Int) { val s = log.toString() }

fun box(): String = listOf(
    roundTrip(A.serializer(), A()),
    roundTrip(A.serializer(), A(3, 4, 5)),
    roundTrip(L.serializer(), L(1)),
).joinToString()
