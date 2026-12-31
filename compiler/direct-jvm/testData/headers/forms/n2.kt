package forms.n2
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun n2(a: Array<*>, b: Array<*>, c: Boolean) = if (c) a else b
