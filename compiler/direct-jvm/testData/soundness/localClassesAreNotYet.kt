// K2: local classes are not yet supported in inline functions.
internal interface K { fun f() }
class C { inline fun g() { class L : K { override fun f() { } } } }
