// K2: one type argument expected. Use 'D3<*>' if you do not intend to pass type arguments.
interface C2<A, B>; interface D3<X> : C2<X, X> { val x: X }
fun b(c: C2<*, Int>) = if (c is D3) 1 else null
fun d(c: C2<out Number, out Number>) = if (c is D3) c.x else null
