// K2: unresolved reference 'length' on receiver of type 'Any?'.
fun f(x: Any?) { when { x is String -> return; else -> throw Exception() }
 x.length }
