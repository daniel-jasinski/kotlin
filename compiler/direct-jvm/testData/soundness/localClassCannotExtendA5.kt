// K2: local class cannot extend a sealed interface.
sealed interface I
fun t() { class C { inner class X : I } }
