package forms.oc20
interface I<T> { fun <T> f(x: T): T = x ; val <T> T.p: Int get() = 1 }
class J : I<Int>
