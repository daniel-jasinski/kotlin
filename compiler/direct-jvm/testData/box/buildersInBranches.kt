// WITH_STDLIB
fun list(b: Boolean) = if (b) listOf("x") else buildList { add("y"); for (i in 0..1) add(get(0).uppercase()) }
fun size(b: Boolean) = (if (b) listOf("x") else buildList { add(size.toString()); addAll(this) }).map { it.length }
fun map(b: Boolean) = if (b) mapOf("x" to 1) else buildMap { put("a", 2) }
fun orElse(b: List<String>?) = b ?: buildList { add("z") }
fun caught(b: Boolean) = try { if (b) error("") else listOf("t") } catch (e: Exception) { buildList { add("c") } }
fun chosen(n: Int) = when (n) { 0 -> null; 1 -> listOf(1); else -> buildList { add(n) } }
fun lazily(b: Boolean) = if (b) sequenceOf("s") else sequence { yield("y"); yield("z") }

fun box(): String {
    if (list(true) + list(false) != listOf("x", "y", "Y", "Y")) return "if: ${list(false)}"
    if (size(false) != listOf(1, 1)) return "receiver: ${size(false)}"
    if (map(false)["a"] != 2 || map(true)["x"] != 1) return "map"
    if (orElse(null) + orElse(listOf("")) != listOf("z", "")) return "elvis"
    if (caught(true) + caught(false) != listOf("c", "t")) return "catch"
    if (chosen(0) != null || chosen(1) != listOf(1) || chosen(7) != listOf(7)) return "when"
    if (lazily(false).joinToString("") + lazily(true).first() != "yzs") return "sequence"
    return "OK"
}
