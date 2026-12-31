package forms.m2
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun m2(a: Class<*>?, b: Class<*>) = a ?: b
