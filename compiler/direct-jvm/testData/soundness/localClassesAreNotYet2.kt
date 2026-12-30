// K2: local classes are not yet supported in inline functions.
class O<T>(internal val x: T) { inline fun f(): Any { class L { fun g() = x }; return L().g() as Any } }
