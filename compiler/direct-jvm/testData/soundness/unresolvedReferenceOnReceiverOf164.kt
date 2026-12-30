// K2: unresolved reference 'r' on receiver of type 'Any'.
class O(val x: Int) { inline fun f() = object { fun r(): Int { class L { fun g() = x }; return L().g() } } }
fun box() = if (O(3).f().r() == 3) "OK" else "no"
