// K2: one type argument expected. Use 'D3<*>' if you do not intend to pass type arguments.
interface C2<A, B>; interface D2<X> : C2<X, List<X>> { val x: X }; interface D3<X> : C2<X?, X> { val x: X }; interface D4<X> : C2<List<X>, Map<X, *>> { val x: X }
interface D5<X, Y> : C2<X, Int> { val y: Y }; interface D6<X> : C2<MutableList<out X>, Int> { val x: X }
fun a(c: C2<Int, List<Int>>) = if (c is D2) c.x else null
fun b(c: C2<Int, *>) = if (c is D2) c.x else null
fun c(c: C2<Int?, *>) = if (c is D3) c.x else null
fun d(c: C2<List<Int>, *>) = if (c is D4) c.x else null
fun e(c: C2<*, Map<Int, *>>) = if (c is D4) c.x else null
fun f(c: C2<MutableList<out Int>, *>) = if (c is D6) c.x else null
fun g(c: C2<out Int, *>) = if (c is D2) c.x else null
