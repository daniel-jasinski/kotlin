// K2: unresolved reference 'x' on receiver of type 'String'.
class b { companion object { val x = "" } }
fun foo(a: String = b.x, b: String = "") {}
