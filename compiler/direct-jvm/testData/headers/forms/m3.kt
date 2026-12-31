package forms.m3
interface LE<I>; interface LB<I : CharSequence>; interface LI<in I>
fun m3(a: Class<*>, b: Class<*>) = try { a } catch (e: Exception) { b }
