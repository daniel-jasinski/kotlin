// K2: conflicting overloads
class C { fun <T> q(x: T) {}
fun <R> q(x: Any?) {} }
