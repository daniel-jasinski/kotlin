package forms.n1
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun n1(a: LE<*>, b: LE<*>?, c: Boolean) = if (c) a else b
