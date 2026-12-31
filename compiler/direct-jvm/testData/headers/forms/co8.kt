package forms.co8
@JvmName("n1") fun <A> of(x: List<A>) = 1
@JvmName("n2") fun <A : Any> of(x: List<A>) = 2
fun f() = of(listOf(1)) + of(listOf(null))
