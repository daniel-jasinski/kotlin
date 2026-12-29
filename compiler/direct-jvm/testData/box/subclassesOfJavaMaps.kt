// The fields of a Java class, such as `size` of `HashMap`, are not the properties that Kotlin sees in it.

class Plain : HashMap<String, Int>()

class Sized : HashMap<String, Int>() {
    override val size: Int get() = 7
}

class Last : LinkedHashMap<Int, Int>() {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Int>?): Boolean = super.size > 2
}

fun box(): String {
    val plain = Plain()
    plain["a"] = 1
    if (plain.toString() != "{a=1}" || "a" !in plain || plain.keys != setOf("a")) return "Fail 1"
    if (Sized().size != 7) return "Fail 2"
    val last = Last()
    for (i in 1..5) last[i] = i
    if (last.keys.toList() != listOf(4, 5)) return "Fail 3: $last"
    return "OK"
}
