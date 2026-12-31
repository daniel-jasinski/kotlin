// K2: non-private inline function 'fun g(): Unit' cannot access members of private class 'set(value: Int): Unit'. non-private inline function 'fun g(): Unit' cannot a
private class O(var x: Int) { fun f() { class L { inline fun g() { x = 2 } }; L().g() } }
