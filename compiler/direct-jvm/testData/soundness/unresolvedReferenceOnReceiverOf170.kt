// K2: unresolved reference 'length' on receiver of type 'Nothing'.
fun f(g: ((String) -> Int)?, h: ((Int) -> Int)?): Int { val k = g ?: h ?: { it.length }; return 1 }
