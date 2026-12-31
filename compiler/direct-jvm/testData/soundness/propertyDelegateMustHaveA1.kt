// K2: property delegate must have a 'getValue(Nothing?, KProperty0<MF>)' method. None of the following functions is
fun interface MF { fun a(h: Int): Int }
val m: MF get() { return { it } }
val n: MF by lazy { { x: Int -> x } }
