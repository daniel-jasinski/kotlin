// K2: one type argument expected. Use 'D3<*>' if you do not intend to pass type arguments.
interface C2<A, B>; interface D3<X> : C2<X?, Int> { val x: X }
fun b(c: C2<Int, *>) = if (c is D3) 1 else null
