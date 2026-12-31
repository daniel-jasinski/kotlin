package forms.l5
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun l5(a: MutableList<*>, b: List<*>, c: Boolean) = if (c) a else b
