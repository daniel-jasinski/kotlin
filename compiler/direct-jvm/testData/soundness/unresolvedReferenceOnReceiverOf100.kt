// K2: unresolved reference 'q' on receiver of type 'I1'.
interface I1
class C { val a by lazy { object : I1 { val q = 1 } } }
fun t() = C().a.q
