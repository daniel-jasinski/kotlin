package forms.ns9
interface I
class V<T>(val e: T)
class Q(val e: Int) : I
fun f(v: V<Int>, e: Q) = v == e
