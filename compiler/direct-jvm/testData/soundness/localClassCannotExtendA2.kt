// K2: local class cannot extend a sealed interface.
sealed interface I
enum class E { A { inner class X : I } }
