// K2: local class cannot extend a sealed class.
sealed class I
enum class E { A { inner class X : I() } }
