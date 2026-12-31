package forms.j6
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun j6(a: LB<in String>, b: LB<in StringBuilder>, c: Boolean) = if (c) a else b
