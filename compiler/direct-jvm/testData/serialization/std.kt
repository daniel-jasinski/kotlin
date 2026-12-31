import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@OptIn(kotlin.time.ExperimentalTime::class, kotlin.uuid.ExperimentalUuidApi::class) @Serializable class A(val a: Pair<Int, String?>, val b: Triple<Int, Int, List<Int>>, val c: Map.Entry<Int, Int>, val d: kotlin.time.Duration, val e: kotlin.uuid.Uuid, val f: Set<Int>, val g: HashMap<Int, Int>, val h: LinkedHashSet<String>, val i: MutableList<Int>, val j: Collection<Int>, val k: kotlin.time.Instant)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1 to null, Triple(1,2,listOf(3)), mapOf(1 to 2).entries.first(), kotlin.time.Duration.ZERO, kotlin.uuid.Uuid.NIL, setOf(1), hashMapOf(1 to 2), linkedSetOf("a"), mutableListOf(1), listOf(4), kotlin.time.Instant.DISTANT_PAST)),
).joinToString()
