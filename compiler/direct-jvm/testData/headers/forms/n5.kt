package forms.n5
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun <T : LE<*>> n5(a: T, b: LE<*>, c: Boolean) = if (c) a else b
