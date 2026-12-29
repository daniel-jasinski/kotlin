// K2: 'internal' type 'K' is accessed from 'public' inline declaration.
internal interface K { fun f() }
class C { inline fun g() { object : K { override fun f() { } } } }
