// K2: the 'g' invocation is part of an inline cycle.
inline fun f() { g() }
inline fun g() { f() }
