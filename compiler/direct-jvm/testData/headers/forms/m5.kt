package forms.m5
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun m5(a: Class<out Number>, b: Class<*>, c: Boolean) = if (c) a else b
