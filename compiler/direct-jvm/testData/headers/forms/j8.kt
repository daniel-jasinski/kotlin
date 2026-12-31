package forms.j8
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun j8(a: LE<in String>?, b: LE<CharSequence>) = a ?: b
