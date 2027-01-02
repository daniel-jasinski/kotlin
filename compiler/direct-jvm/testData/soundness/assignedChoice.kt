// K2: variable expected.
val b = mutableListOf<Any>(1); val n: MutableList<Any>? = null; val m: MutableList<Any>? = b; val any: Any = b; val t = true
fun box(): String { (n ?: b) = b; return "$b" }
