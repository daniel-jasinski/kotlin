// K2: value class cannot be recursive.
@JvmInline value class A(val b: B)
@JvmInline value class B(val a: A)
