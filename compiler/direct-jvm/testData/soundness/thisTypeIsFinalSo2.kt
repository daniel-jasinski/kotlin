// K2: this type is final, so it cannot be extended.
class O(val x: Int) { private class P; inline fun f() = object { fun r() { class L : P() } } }
