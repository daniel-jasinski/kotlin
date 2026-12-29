// K2: anonymous object cannot extend a sealed interface.
sealed interface S
val x = object : S {}
