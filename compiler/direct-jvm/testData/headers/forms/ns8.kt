package forms.ns8
data class V<T>(val e: T)
class Q(val e: Int)
fun f(v: V<Int>, e: Q) = v != e
