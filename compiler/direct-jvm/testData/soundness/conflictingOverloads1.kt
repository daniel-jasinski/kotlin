// K2: conflicting overloads:
@JvmName("n1") fun <A, X : List<A>> X.of() = 1
@JvmName("n2") fun <B, X : List<B>> X.of() = 2
