package forms.j9
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun j9(a: LE<in String>, b: LE<CharSequence>) = listOf(listOf(a), listOf(b))
