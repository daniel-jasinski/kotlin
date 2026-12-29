// K2: local class cannot extend a sealed interface.
sealed interface S
fun f() { class L : S }
