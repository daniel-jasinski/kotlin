// K2: local class cannot extend a sealed interface.
sealed interface I
val o = object { inner class X : I }
