// K2: local functions are not yet supported in inline functions.
inline fun f(x: () -> Unit) { fun g() {}; g(); x() }
fun k() { f { fun g() {}; g() }; fun g() {}; g() }
