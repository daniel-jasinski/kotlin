package forms.co22
interface P<in T>; interface Q<out T>
@JvmName("n1") fun <A : CharSequence> of(x: P<A>, y: Q<A>) = 1
@JvmName("n2") fun <A : Any> of(x: P<A>, y: Q<A>) = 2
@JvmName("n3") fun <A : String, B : A> of(x: P<A>, y: Q<B>) = 2
