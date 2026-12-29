// K2: value class cannot be local or inner.
fun f() { @JvmInline value class V(val x: Int) }
