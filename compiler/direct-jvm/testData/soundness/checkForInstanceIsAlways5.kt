// K2: check for instance is always 'false'.
enum class E { A }
fun t(e: E) = e is Comparable<*>
fun u(e: E?) = when (e) { is String -> 1; else -> 2 }
