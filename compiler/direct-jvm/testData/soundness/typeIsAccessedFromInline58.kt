// K2: 'private-in-class' type 'O.P' is accessed from 'public' inline declaration.
class O(val x: Int) { private class P; inline fun f() = object { fun r() { class L { fun g(): P = TODO() } } } }
