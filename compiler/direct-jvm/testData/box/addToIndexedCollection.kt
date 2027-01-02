class M(val m: MutableList<Int>) { operator fun get(i: Int) = m; operator fun set(i: String, x: List<Int>) { m.clear() } }
private fun result(): String { val l = listOf(mutableListOf(1), mutableListOf(2)); for (i in l.indices) l[i] += 7; val m = mapOf("a" to mutableSetOf(1)); m.getValue("a") += 3; val k = M(mutableListOf(1)); return "$l$m" }

fun box(): String = result().let { if (it == "[[1, 7], [2, 7]]{a=[1, 3]}") "OK" else it }
