package forms.k2
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun k2(a: LI<*>, b: LI<String>, c: Boolean) = if (c) a else b
