// K2: non-private inline function 'fun g(): Int' cannot access members of private class 'fun x(): Int'.
private interface I { fun x() = 1 }; class P : Any() { fun f(): Int { class L : I { inline fun g() = x() }; return L().g() } }
