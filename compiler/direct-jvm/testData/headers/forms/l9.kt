package forms.l9
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun l9(a: Class<*>, b: Class<*>, c: Boolean) = run { if (c) return@run a; b }
