// K2: return type mismatch: expected 'Int', actual 'BD<Int, Nothing>'.
class BD<I, O>(val i: (O) -> I, val o: () -> O)
class ST(val code: Int)
fun p(): Int = BD(ST::code, { error("x") })
