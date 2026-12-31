// K2: conflicting overloads:
@JvmName("n1") fun <A> of(x: List<A>) = 1
@JvmName("n2") fun <A : Any?> of(x: List<A>) = 2
