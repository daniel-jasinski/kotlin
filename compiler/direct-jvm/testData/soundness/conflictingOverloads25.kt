// K2: conflicting overloads:
@JvmName("n1") fun <A> of(x: List<A>) where A : Any, A : CharSequence = 1
@JvmName("n2") fun <A> of(x: List<A>) where A : CharSequence = 2
