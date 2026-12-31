// K2: non-private inline function 'fun g(): String' cannot access members of private class 'val name: String'.
private enum class O { A, B; fun f(): String { class L { inline fun g() = name }; return L().g() } }
