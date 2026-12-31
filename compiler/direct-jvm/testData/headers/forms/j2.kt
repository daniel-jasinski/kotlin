package forms.j2
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun j2(a: LE<*>, b: LE<in String>) = listOf(a, b)
