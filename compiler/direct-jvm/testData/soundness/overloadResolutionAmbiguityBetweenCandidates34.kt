// K2: overload resolution ambiguity between candidates:
interface A; interface B
val A.symbol: Int get() = 1
val B.symbol: Int get() = 2
fun f(b: A) = if (b is B) b.symbol else 0
