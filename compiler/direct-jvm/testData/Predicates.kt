package sample.calc
enum class Sign { MINUS, ZERO, PLUS }
fun isZero(s: Sign) = if (s == Sign.ZERO) "zero" else "other"
fun selectSign(i: Int) = if (i != 0) Sign.PLUS else Sign.ZERO
fun sameText(a: String, b: String) = if (a == b) 1 else 0
fun selectChar(c: Char) = if (c == 'Q') "quit" else "continue"
fun referenceEquals(a: Sign, b: Sign) = if (a !== b) "different" else "same"
fun atStart(i: Int) = if (0 == i) 1 else 2
fun beyond(i: Int) = if (i == 42) 1 else 2
fun yes(b: Boolean) = if (b == true) 1 else 2
fun no(b: Boolean) = if (b != false) 1 else 2
