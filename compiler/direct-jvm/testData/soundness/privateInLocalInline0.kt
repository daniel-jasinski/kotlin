// K2: non-private inline function 'fun g(): Int' cannot access members of private class 'val x: Int'.
private class O(internal val x: Int) { fun f() = object { fun r(): Int { class L { inline fun g() = x }; return L().g() } } }
