// K2: candidate 'fun <A, B : List<A>> I<A, B>.e(): A' is inapplicable because of a receiver type mismatch. Actual r
class I<A, B : List<A>>(val a: A, val b: B) { fun m(): B = b }
fun <A, B : List<A>> I<A, B>.e(): A = b.first()
val <A, B : List<A>> I<A, B>.p: A get() = b.first()
fun s(i: I<*, ArrayList<Int>>) = i.e()
