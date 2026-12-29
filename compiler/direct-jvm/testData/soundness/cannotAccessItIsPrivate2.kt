// K2: cannot access 'm': it is private in 'C'.
class C { private var n = 0; var m = 1; private set }
fun f(c: C?) { c?.m = 2 }
