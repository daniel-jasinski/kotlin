// K2: cannot access 'object N : Any': it is private in 'A'.
import A.N
class A { private object N { val x = 1 } }
fun box() = N.x
