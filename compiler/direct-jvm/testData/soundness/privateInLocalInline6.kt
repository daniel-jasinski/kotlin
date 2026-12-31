// K2: non-private inline function 'fun g(): Int' cannot access members of private class 'val x: Int'.
private object O { val x = 1; fun f(): Int { val l = object { inline fun g() = x }; return l.g() } }
