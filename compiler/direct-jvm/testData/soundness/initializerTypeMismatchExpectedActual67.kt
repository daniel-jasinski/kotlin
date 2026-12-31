// K2: initializer type mismatch: expected 'MF', actual 'KFunction1<Int, Int>'.
fun interface MF { fun a(h: Int): Int }
val m: MF = Int::inc
