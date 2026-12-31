package forms.dl7
interface C2<A, B>; interface D3<X> : C2<X, X?> { val x: X }
fun d(c: C2<Int, Int?>) = if (c is D3) c.x else null
fun e(c: C2<Int, Int>) = if (c is D3) 1 else null
