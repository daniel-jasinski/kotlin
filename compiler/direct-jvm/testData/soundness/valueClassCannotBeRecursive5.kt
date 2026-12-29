// K2: value class cannot be recursive.
@JvmInline value class V(val x: W)
@JvmInline value class W(val x: V?)
