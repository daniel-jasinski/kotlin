// K2: the signature of 'constructor(): B.P' contains 'private-in-class' type 'B.P', but is accessed from 'internal' inline declaration.
class B { private class P { fun x() = 1 } ; internal inline fun f() { P().x() } }
