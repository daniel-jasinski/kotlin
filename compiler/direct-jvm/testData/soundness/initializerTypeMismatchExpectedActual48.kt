// K2: initializer type mismatch: expected 'Array<(Int) -> Low>', actual 'Array<KFunction<Low>>'.
open class Low(val c: Int); class L1(c: Int) : Low(c); class L2(c: Int, val b: Boolean = true) : Low(c); class L3(val q: Int) { }
val ps: Array<(Int) -> Low> = arrayOf(::L1, ::L2)
fun box() = if (ps[1](3).c == 3) "OK" else "no"
