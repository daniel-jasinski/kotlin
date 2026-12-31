package forms.co11
@JvmName("n1") fun <A : Comparable<A>> of(x: A) = 1
@JvmName("n2") fun <B, A : Comparable<B>> of(x: A) = 2
