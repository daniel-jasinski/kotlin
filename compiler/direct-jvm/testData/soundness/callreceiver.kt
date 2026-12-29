// K2: const 'val' initializer must be a constant value.
object O { const val K = 1 }
fun v() = O
const val Z = v().K
