// K2: non-private inline function 'get(): Int' cannot access members of private class 'val x: Int'.
private class O(val x: Int) { fun f(): Int { class L { inline val g get() = x }; return L().g } }
