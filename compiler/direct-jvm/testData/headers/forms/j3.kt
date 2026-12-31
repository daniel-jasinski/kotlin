package forms.j3
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun j3(a: LE<*>, b: LE<out String>) = listOf(a, b)
