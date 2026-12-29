// K2: unresolved reference 'length' on receiver of type 'Any'.
fun f(x: Any?, y: String?, z: String) { var a = x; a = y ?: z; a.length }
