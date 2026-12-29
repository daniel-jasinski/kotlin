// K2: return type mismatch: expected 'Map<Any, Long>', actual 'Map<CapturedType(*), Long>'.
class CS<B : Any>(val m: Map<B, Long>) { fun g(): Map<B, Long> = m }
fun <B : Any> List<CS<*>>.ag(tr: (CS<*>) -> Map<B, Long>): Map<B, Long> = tr(this[0])
fun f(l: List<CS<*>>) { val y: Map<Any, Long> = l.ag { it.g() } }
