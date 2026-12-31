package forms.propD
class Se; interface A; interface B : A
context(_: Se) val A.symbol: Int get() = 1
context(_: Se) val B.symbol: String get() = ""
context(_: Se) fun f(b: B): String = b.symbol
context(_: Se) fun g(b: A) = b.symbol
