// K2: non-private inline function 'fun g(): Int' cannot access members of private class 'val x: Int'.
private class O(val x: Int) { fun f(): Int { class L { private inline fun g() = x; fun q() = g() }; return L().q() } }
