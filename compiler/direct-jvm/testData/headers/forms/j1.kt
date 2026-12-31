package forms.j1
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun j1(a: LE<*>, b: LE<String>) = listOf(a, b)
