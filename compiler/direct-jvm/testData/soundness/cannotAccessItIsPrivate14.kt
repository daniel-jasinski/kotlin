// K2: cannot access 'class Nested : Any': it is private in 'K'.
class K { private class Nested { fun f() = 1 } }
fun g() = K.Nested::f
