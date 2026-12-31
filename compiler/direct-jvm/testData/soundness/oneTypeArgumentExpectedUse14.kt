// K2: one type argument expected. Use 'D2<*>' if you do not intend to pass type arguments.
interface C2<A, B>; interface D2<X> : C2<List<X>, Int> { val x: X }
fun b(c: C2<*, *>) = if (c is D2) 1 else null
