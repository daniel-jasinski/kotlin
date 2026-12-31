// K2: unresolved reference 'N'.
interface I { class N(val a: Int) }
fun g() = object : I { val n = I.N(1) }
fun h() = object : I { val n = N(1) }
