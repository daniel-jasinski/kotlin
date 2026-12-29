// K2: unresolved reference 'length' on receiver of type 'Any'.
class C { var a: Any? = null; fun f(y: String?, z: String) { val b: Any; b = y ?: z; b.length } }
