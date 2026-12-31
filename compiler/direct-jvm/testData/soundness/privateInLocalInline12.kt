// K2: non-private inline function 'fun g(): Int' cannot access members of private class 'fun Int.e(): Int'.
private class O(val x: Int) { fun Int.e() = this; fun f(): Int { class L { inline fun g() = 1.e() }; return L().g() } }
