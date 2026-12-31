import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val p0: Long, val p1: Long, val p2: Long, val p3: Long, val p4: Long, val p5: Long, val p6: Long, val p7: Long, val p8: Long, val p9: Long, val p10: Long, val p11: Long, val p12: Long, val p13: Long, val p14: Long, val p15: Long, val p16: Long, val p17: Long, val p18: Long, val p19: Long, val p20: Long, val p21: Long, val p22: Long, val p23: Long, val p24: Long, val p25: Long, val p26: Long, val p27: Long, val p28: Long, val p29: Long, val p30: Long, val p31: Long)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(0L, 1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L, 15L, 16L, 17L, 18L, 19L, 20L, 21L, 22L, 23L, 24L, 25L, 26L, 27L, 28L, 29L, 30L, 31L)),
).joinToString()
