// K2: initializer type mismatch: expected 'MF', actual '(Int) -> Int'.
fun interface MF { fun a(h: Int): Int }
val f: (Int) -> Int = { it }
val m: MF = f
