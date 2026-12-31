package forms.l4
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun l4(a: Map<String, *>, b: Map<Int, *>, c: Boolean) = if (c) a else b
