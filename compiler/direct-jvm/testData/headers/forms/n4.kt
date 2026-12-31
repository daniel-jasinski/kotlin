package forms.n4
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun n4(a: Array<out CharSequence>, b: Array<String>, c: Boolean) = if (c) a else b
