// K2: initializer type mismatch: expected 'Array<(Int) -> Low1>', actual 'Array<KFunction2<Int, IntArray, Low1>>'.
class Low1(c: Int, vararg x: Int) { val z = c }
val ps: Array<(Int) -> Low1> = arrayOf(::Low1)
val qs: List<(Int) -> Low1> = listOf(::Low1)
fun box() = if (ps[0](3).z == 3) "OK" else "no"
