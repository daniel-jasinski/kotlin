import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val p0: Int = 0, val p1: Int, val p2: Int, val p3: Int, val p4: Int, val p5: Int = 5, val p6: Int, val p7: Int, val p8: Int, val p9: Int, val p10: Int = 10, val p11: Int, val p12: Int, val p13: Int, val p14: Int, val p15: Int = 15, val p16: Int, val p17: Int, val p18: Int, val p19: Int, val p20: Int = 20, val p21: Int, val p22: Int, val p23: Int, val p24: Int, val p25: Int = 25, val p26: Int, val p27: Int, val p28: Int, val p29: Int, val p30: Int = 30, val p31: Int, val p32: Int)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(p0 = 0, p1 = 1, p2 = 2, p3 = 3, p4 = 4, p5 = 5, p6 = 6, p7 = 7, p8 = 8, p9 = 9, p10 = 10, p11 = 11, p12 = 12, p13 = 13, p14 = 14, p15 = 15, p16 = 16, p17 = 17, p18 = 18, p19 = 19, p20 = 20, p21 = 21, p22 = 22, p23 = 23, p24 = 24, p25 = 25, p26 = 26, p27 = 27, p28 = 28, p29 = 29, p30 = 30, p31 = 31, p32 = 32)),
).joinToString()
