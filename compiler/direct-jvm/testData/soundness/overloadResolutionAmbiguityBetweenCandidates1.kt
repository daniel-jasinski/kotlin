// K2: overload resolution ambiguity between candidates:
interface A; interface C; interface B : A, C
val A.symbol: Int get() = 1
val C.symbol: Int get() = 2
fun f(b: B) = b.symbol
