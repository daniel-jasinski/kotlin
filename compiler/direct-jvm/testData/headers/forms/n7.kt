package forms.n7
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun n7(a: LE<LE<*>>, b: LE<LE<String>>, c: Boolean) = if (c) a else b
