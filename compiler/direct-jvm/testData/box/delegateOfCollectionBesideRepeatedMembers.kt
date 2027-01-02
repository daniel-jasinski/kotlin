interface D : MutableList<String> { override fun add(element: String): Boolean; override val size: Int; override fun remove(element: String): Boolean; override fun removeAt(index: Int): String }
class E(a: MutableList<String>) : D, MutableList<String> by a
private fun result(): String { val d: D = E(mutableListOf("x")); d.add("y"); d.remove("x"); return "${d.size}${d[0]}${d.removeAt(0)}" }

fun box(): String = result().let { if (it == "1yy") "OK" else it }
