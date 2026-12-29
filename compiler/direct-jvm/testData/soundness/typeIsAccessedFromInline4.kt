// K2: 'internal' type 'K' is accessed from 'public' inline declaration.
internal open class K { fun f() {} }
class C { inline fun g() = object : K() { }.f() }
