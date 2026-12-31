// K2: value class cannot be recursive.
@JvmInline value class A<T : A<T>>(val x: T)
