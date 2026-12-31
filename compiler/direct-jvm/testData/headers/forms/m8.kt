package forms.m8
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun m8(a: LE<*>, b: LE<*>) = setOf(a, b, a)
