// K2: operator '==' cannot be applied to 'V' and 'Q'.
@JvmInline value class V(val e: Int); class Q(val e: Int)
fun f(v: V, e: Q) = v == e
