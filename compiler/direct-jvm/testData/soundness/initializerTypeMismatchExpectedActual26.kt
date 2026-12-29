// K2: initializer type mismatch: expected 'Int', actual 'Int?'.
class C(val l: List<Int>)
fun f(c: C?) { val x: Int = c?.l[0] }
