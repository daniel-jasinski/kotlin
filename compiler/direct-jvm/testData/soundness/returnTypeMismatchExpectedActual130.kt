// K2: return type mismatch: expected 'Int', actual 'BD<Nothing>'.
class BD<O>(val o: () -> O?, val i: (O) -> Int)
class ST(val code: Int)
fun p(): Int = BD({ null }, ST::code)
