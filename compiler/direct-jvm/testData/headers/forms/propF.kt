package forms.propF
class Se; interface A; interface B : A
context(_: Se) fun A.symbol(): Int = 1
context(_: Se) fun B.symbol(): String = ""
context(_: Se) fun f(b: B): String = b.symbol()
context(_: Se) fun g(b: A) = b.symbol()
