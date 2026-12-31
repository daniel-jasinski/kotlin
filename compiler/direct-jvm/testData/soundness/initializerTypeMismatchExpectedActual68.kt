// K2: initializer type mismatch: expected 'MF', actual 'KFunction1<Int, Int>'.
fun interface MF { fun a(h: Int): Int }
val m: Any = { 1 }
val n: MF = if (true) Int::inc else { it }
