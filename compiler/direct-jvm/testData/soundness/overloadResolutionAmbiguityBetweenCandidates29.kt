// K2: overload resolution ambiguity between candidates
class P { operator fun inc() = this }
fun t() { var a: P? = P(); a = null; if (a != null) a++ }
