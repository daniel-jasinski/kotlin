package forms.j7
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun j7(a: LE<in String>, b: LE<CharSequence>, c: Boolean) = if (c) a else b
