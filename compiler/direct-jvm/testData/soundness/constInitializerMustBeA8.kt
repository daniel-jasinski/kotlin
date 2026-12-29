// K2: const 'val' initializer must be a constant value.
enum class E { A }
const val a = E.A.name
const val b = E.valueOf("A").name
