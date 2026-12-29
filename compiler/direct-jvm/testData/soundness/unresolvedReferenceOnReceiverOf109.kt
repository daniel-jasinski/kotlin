// K2: unresolved reference 'length' on receiver of type 'Any?'.
fun f(x: Any?) { while (true) { try { x as String; break } finally { println() }
 x.length } }
