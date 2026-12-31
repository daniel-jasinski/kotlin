package forms.j5
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun j5(a: LB<in String>, b: LB<CharSequence>) = listOf(a, b)
