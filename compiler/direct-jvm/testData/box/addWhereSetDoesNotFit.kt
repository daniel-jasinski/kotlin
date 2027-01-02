private fun result(): String { val l = mutableListOf(mutableListOf(1)); l[0] += 7; return "$l" }

fun box(): String = result().let { if (it == "[[1, 7]]") "OK" else it }
