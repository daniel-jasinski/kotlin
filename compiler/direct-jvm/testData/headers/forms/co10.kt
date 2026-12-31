package forms.co10
@JvmName("n1") fun <A : Comparable<A>> of(x: List<A>) = 1
@JvmName("n2") fun <A : Comparable<*>> of(x: List<A>) = 2
