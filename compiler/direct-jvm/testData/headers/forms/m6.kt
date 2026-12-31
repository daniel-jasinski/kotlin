package forms.m6
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun m6(a: Class<out Number>, b: Class<Int>, c: Boolean) = if (c) a else b
