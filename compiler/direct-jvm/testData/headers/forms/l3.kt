package forms.l3
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun l3(a: LE<*>, c: Boolean) = if (c) a else a
