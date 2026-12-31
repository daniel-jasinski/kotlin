// K2: non-private inline function 'fun g(): Int' cannot access members of private class 'val x: Int'.
class P { private inner class O(val x: Int) { fun f(): Int { class L { inline fun g() = x }; return L().g() } } }
