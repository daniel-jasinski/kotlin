package forms.propA
interface A; interface B : A; interface S1; interface S2 : S1
val A.symbol: S1 get() = TODO()
val B.symbol: S2 get() = TODO()
fun f(b: B): S2 = b.symbol
fun g(b: A) = b.symbol
fun h(b: A) = if (b is B) b.symbol else null
