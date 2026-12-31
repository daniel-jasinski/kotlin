// K2: conflicting overloads:
@JvmName("n1") fun <A : CharSequence> of(x: List<in A>) = 1
@JvmName("n2") fun <A : String> of(x: List<in A>) = 2
