// K2: unresolved reference 'it'.
fun interface MF { fun a(h: Int): Int }
fun f(b: Boolean): MF = if (b) { { it } } else { { it + 1 } }
fun g(b: Boolean): MF = when { b -> { x -> x }; else -> { x: Int -> x } }
fun h(m: MF?): MF = m ?: { it }
fun i(m: MF?): MF = try { { it } } catch (e: Exception) { { 1 } }
