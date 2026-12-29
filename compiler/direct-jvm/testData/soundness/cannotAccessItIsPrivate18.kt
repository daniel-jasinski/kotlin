// K2: cannot access 'class N : Any': it is private in 'A'.
import A.N
class A { private class N { companion object { val x = 1 } } }
fun box() = N.x
