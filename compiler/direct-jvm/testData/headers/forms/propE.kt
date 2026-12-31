package forms.propE
class Se; interface A; interface B : A
context(_: Se) val A.symbol: Int get() = 1
val B.symbol: String get() = ""
context(_: Se) fun f(b: B): String = b.symbol
fun g(b: B) = b.symbol
