package forms.j4
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun j4(a: LB<*>, b: LB<String>) = listOf(a, b)
