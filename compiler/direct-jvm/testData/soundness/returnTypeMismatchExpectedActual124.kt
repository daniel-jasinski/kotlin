// K2: return type mismatch: expected 'Int', actual 'BD<Int, Nothing>'.
class BD<I, O>(val o: (I) -> O, val i: (O) -> I)
class ST(val code: Int)
fun p(): Int = BD({ error("x") }, { s: ST -> s.code })
