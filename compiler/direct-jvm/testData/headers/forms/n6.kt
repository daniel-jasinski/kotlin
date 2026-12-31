package forms.n6
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun n6(a: Comparable<*>, b: Comparable<*>, c: Boolean) = if (c) a else b
