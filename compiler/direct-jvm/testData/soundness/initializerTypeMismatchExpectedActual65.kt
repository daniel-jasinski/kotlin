// K2: initializer type mismatch: expected 'MF', actual '(Int, ??? (Unknown type for value parameter b)) -> Int'.
fun interface MF { fun a(h: Int): Int }
val m: MF = { a, b -> 1 }
