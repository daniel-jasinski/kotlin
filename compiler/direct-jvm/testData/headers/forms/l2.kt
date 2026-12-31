package forms.l2
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun l2(a: LE<*>, b: LE<*>, c: Boolean) = if (c) a else b
