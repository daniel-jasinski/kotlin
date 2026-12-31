// K2: non-private inline function 'set(v: Int): Unit' cannot access members of private class 'val x: Int'.
private class O(val x: Int) { fun f(): Int { class L { inline var g: Int get() = 1; set(v) { x.hashCode() } }; L().g = 1; return 1 } }
