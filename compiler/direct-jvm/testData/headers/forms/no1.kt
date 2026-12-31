package forms.no1
class C { external fun a(x: Int): Int; private external fun b(); protected external fun p(s: String?, vararg x: Int): Array<String>; companion object { external fun c(); private external fun q(): Long } ; fun t() { b(); q(); c() } }
external fun e(x: String): String
private external fun e2(x: String): String
internal external fun e3(x: String): String
object O { external fun f(); @JvmStatic external fun g(s: String) }
fun u() { e2(""); O.g("") }
