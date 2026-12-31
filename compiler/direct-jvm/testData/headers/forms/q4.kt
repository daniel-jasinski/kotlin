package forms.q4
class I<A, B : List<A>>(val a: A, val b: B) { fun m(): B = b }
fun <A, B : List<A>> I<A, B>.e(): A = b.first()
val <A, B : List<A>> I<A, B>.p: A get() = b.first()
fun k(i: I<out CharSequence, *>) = i.p
