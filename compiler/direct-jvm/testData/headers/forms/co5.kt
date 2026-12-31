package forms.co5
@JvmName("n1") fun <A : Any> of(x: List<A>) = 1
@JvmName("n2") fun <A : CharSequence> of(x: List<A>) = 2
fun f() = of(listOf(1)) + of(listOf(""))
