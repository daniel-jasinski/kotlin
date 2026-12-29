// K2: value class cannot be recursive.
@JvmInline value class V<T : V<T>>(val x: T?)
