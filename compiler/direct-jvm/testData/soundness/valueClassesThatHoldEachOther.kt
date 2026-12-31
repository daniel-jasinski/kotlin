// K2: value class cannot be recursive.
@JvmInline value class A<T : B>(val x: T)
@JvmInline value class B(val y: A<B>)
