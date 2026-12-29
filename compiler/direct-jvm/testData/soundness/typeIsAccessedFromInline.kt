// K2: 'internal' type 'K' is accessed from 'public' inline declaration.
internal interface K { fun f() }
class C { inline fun g(crossinline f: (Int) -> Any) = object : K { override fun f() { f(1) } }.f() }
