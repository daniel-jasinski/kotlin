// K2: candidate 'val <A, B : List<A>> I<A, B>.p: A' is inapplicable because of a receiver type mismatch. Actual rec
class I<A, B : List<A>>(val a: A, val b: B) { fun m(): B = b }
fun f(i: I<*, *>) = i.b
fun g(i: I<*, *>) = i.m().first()
fun <A, B : List<A>> I<A, B>.e(): A = b.first()
fun h(i: I<*, *>) = i.e()
val <A, B : List<A>> I<A, B>.p: A get() = b.first()
fun j(i: I<*, *>) = i.p
fun k(i: I<out CharSequence, *>) = i.p
fun l(i: I<String, *>) = i.p.length
fun m(i: I<*, out List<Int>>) = i.p
fun n(i: I<*, ArrayList<Int>>) = i.p
