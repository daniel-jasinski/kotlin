// K2: initializer type mismatch: expected 'MF', actual '() -> Int'.
abstract class MF { abstract fun a(h: Int): Int }
val m: MF = { 1 }
