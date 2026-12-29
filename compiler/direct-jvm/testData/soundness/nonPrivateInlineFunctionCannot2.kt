// K2: non-private inline function 'fun g(): Unit' cannot access members of private class 'constructor(): B.P'.
class B { private class P { fun x() = 1 } ; fun f() { object { private inline fun g() { P() } } } }
