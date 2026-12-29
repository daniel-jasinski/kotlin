// K2: unresolved reference 'name' on receiver of type 'Any'.
class V(val name: String)
fun f(v: List<V>?) { val p: Map<String, *>? by lazy { val w = v ?: return@lazy null
 w.associateBy { it.name } }
 p?.get("")?.name }
