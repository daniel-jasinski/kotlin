// K2: unresolved reference 'g' on receiver of type 'Any'.
fun f(x: Any?, y: C?) { if (y === x) { x?.g() } }
class C { fun g() {} }
