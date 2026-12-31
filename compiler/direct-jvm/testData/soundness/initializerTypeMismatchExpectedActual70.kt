// K2: initializer type mismatch: expected 'MF', actual '() -> Int'.
interface MF { fun a(h: Int): Int }
val m: MF = { 1 }
