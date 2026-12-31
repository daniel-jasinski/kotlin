// K2: return type mismatch: expected 'Int', actual 'BD<Nothing>'.
class BD<O>(val o: () -> O)
fun p(): Int = BD { error("x") }
