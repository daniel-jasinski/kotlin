// K2: anonymous object cannot extend a sealed interface.
sealed interface I
fun t() { val x = object : I {} }
