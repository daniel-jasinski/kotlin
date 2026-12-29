// K2: initializer type mismatch: expected 'Int', actual 'Int?'.
class C { var n = 0; var m: Int? = 0; val v = 1 }
fun f(c: C?) { val x: Int = c?.n++ }
