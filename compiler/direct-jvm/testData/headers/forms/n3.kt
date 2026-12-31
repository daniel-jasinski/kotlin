package forms.n3
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun n3(a: Array<*>, b: Array<String>, c: Boolean) = if (c) a else b
