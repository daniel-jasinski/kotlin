// K2: initializer type mismatch: expected 'MF', actual '(String) -> Int'.
fun interface MF { fun a(h: Int): Int }
val m: MF = { x: String -> 1 }
