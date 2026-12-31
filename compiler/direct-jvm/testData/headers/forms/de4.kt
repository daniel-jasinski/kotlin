package forms.de4
interface I { fun <T> f(x: T): Int }
class J(val i: I) : I by i
