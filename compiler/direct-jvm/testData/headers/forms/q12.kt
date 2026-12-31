package forms.q12
class I<A, B : List<A>>(val a: A, val b: B) { fun m(): B = b }
fun <A, B : List<A>> I<A, B>.e(): A = b.first()
val <A, B : List<A>> I<A, B>.p: A get() = b.first()
fun t(i: I<*, out ArrayList<Int>>) = i.e()
