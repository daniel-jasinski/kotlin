package forms.i1
fun interface MF { fun a(h: Int): Int }
val m: MF = { it }
val m1: MF? = { x -> x }
val m2: MF = { x: Int -> x }
val m3: MF = fun(x: Int) = x
val m4: MF = fun(x: Int): Int { return x }
