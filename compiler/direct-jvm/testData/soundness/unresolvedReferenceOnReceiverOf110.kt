// K2: unresolved reference 'length' on receiver of type 'Any?'.
fun f(x: Any?) { try { x as String; return } finally { println() }
 x.length }
