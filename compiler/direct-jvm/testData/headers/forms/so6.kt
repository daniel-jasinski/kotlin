package forms.so6
interface I
interface J
class X : I, J
class Y : I, J
fun f(x: X, y: Y, i: I) = listOf(x, y).contains(i)
