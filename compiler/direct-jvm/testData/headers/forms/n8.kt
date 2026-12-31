package forms.n8
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun n8(a: LE<*>, c: Boolean) = if (c) a else null
