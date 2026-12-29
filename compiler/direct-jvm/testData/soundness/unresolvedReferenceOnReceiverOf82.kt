// K2: unresolved reference 'name' on receiver of type 'Any'.
class V(val name: String)
fun f(p: Map<String, *>?, n: String): String? { return p?.get(n)?.name ?: return null }
