// K2: local functions are not yet supported in inline functions.
internal interface K
class C { inline fun g() { fun h(k: K) {} } }
