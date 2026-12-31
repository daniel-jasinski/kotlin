package forms.l6
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun l6(a: MutableList<*>, b: MutableList<*>, c: Boolean) = if (c) a else b
