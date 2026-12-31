// K2: non-private inline function 'fun g(): Int' cannot access members of private class 'fun h(): Int'.
private class O(val x: Int) { fun h() = 1; fun f(): Int { class L { inline fun g() = h() }; return L().g() } }
