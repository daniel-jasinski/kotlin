// K2: operator '==' cannot be applied to 'E' and 'Q'.
enum class E { A, B }; class Q(val e: Int)
fun f(v: E, e: Q) = v == e
