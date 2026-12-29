// K2: unresolved reference 'name' on receiver of type 'Any'.
class V(val name: String)
fun f() { val p: Any by lazy { V("") }
 p.name }
