import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable open class A(val p0: String = "0", val p1: String = "1", val p2: String = "2", val p3: String = "3", val p4: String = "4", val p5: String = "5", val p6: String = "6", val p7: String = "7", val p8: String = "8", val p9: String = "9", val p10: String = "10", val p11: String = "11", val p12: String = "12", val p13: String = "13", val p14: String = "14", val p15: String = "15", val p16: String = "16", val p17: String = "17", val p18: String = "18", val p19: String = "19", val p20: String = "20", val p21: String = "21", val p22: String = "22", val p23: String = "23", val p24: String = "24", val p25: String = "25", val p26: String = "26", val p27: String = "27", val p28: String = "28", val p29: String = "29", val p30: String = "30", val p31: String = "31", val p32: String = "32", val p33: String = "33", val p34: String = "34", val p35: String = "35", val p36: String = "36", val p37: String = "37", val p38: String = "38", val p39: String = "39", val p40: String = "40", val p41: String = "41", val p42: String = "42", val p43: String = "43", val p44: String = "44", val p45: String = "45", val p46: String = "46", val p47: String = "47", val p48: String = "48", val p49: String = "49", val p50: String = "50", val p51: String = "51", val p52: String = "52", val p53: String = "53", val p54: String = "54", val p55: String = "55", val p56: String = "56", val p57: String = "57", val p58: String = "58", val p59: String = "59", val p60: String = "60", val p61: String = "61", val p62: String = "62", val p63: String = "63", val p64: String = "64", val p65: String = "65", val p66: String = "66", val p67: String = "67", val p68: String = "68", val p69: String = "69")
@Serializable class B(val z: Int, val y: List<Int> = listOf(1)) : A(p3 = "q")

fun box(): String = listOf(
    roundTrip(A.serializer(), A(p69 = "z")),
    roundTrip(B.serializer(), B(1)),
).joinToString()
