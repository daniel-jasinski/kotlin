// K2: inapplicable candidate(s): val code: Int
class BD<O>(val o: O, val i: (O) -> Int)
class ST(val code: Int)
fun p() = BD(null, ST::code)
