package forms.propG
class Se; class S2; interface A
context(_: Se) val A.symbol: Int get() = 1
context(_: S2) val A.symbol: String get() = ""
context(_: Se) fun f(b: A) = b.symbol
