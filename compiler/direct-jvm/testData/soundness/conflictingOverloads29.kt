// K2: conflicting overloads:
@JvmName("n1") fun <A : CharSequence> of(x: (A) -> Unit) = 1
@JvmName("n2") fun <A : String> of(x: (A) -> Unit) = 2
