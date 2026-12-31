package forms.l1
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun l1(a: List<*>, b: List<*>, c: Boolean) = if (c) a else b
