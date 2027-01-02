val b = mutableListOf<Any>(1); val n: MutableList<Any>? = null; val m: MutableList<Any>? = b; val any: Any = b; val t = true
private fun result(): String { (n ?: b) += 2; (m ?: return "no") += 3; (m ?: mutableListOf()) += 4; return "$b" }

fun box(): String = result().let { if (it == "[1, 2, 3, 4]") "OK" else it }
