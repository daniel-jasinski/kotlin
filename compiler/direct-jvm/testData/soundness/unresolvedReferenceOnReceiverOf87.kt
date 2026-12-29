// K2: unresolved reference 'g' on receiver of type 'Any'.
open class C { fun g() {} }
fun f(x: Any?, y: C) { if (x == y) { x.g() } }
