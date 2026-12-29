// WITH_STDLIB
fun noElse(b: Boolean, c: Boolean): Any? = b.let { if (it) 1 else if (c) 2 }
fun noElseInside(b: Boolean, c: Boolean): Any? = b.let { if (it) { if (c) 1 } else 2 }
fun noElseWhen(n: Int): Any? = n.let { when (it) { 1 -> "one"; 2 -> "two" } }
fun early(b: Boolean): List<String> { val all by lazy { if (b) return@lazy emptyList(); listOf("x") }; return all }
fun earlyMutable(b: Boolean) = run { if (b) return@run mutableListOf(); listOf(1) }

class Once(make: () -> Int) {
    private var running = false
    val value: Int by lazy(LazyThreadSafetyMode.PUBLICATION) { running = true; make().also { running = false } }
}

fun box(): String {
    check(noElse(true, true) == Unit && noElse(false, false) == Unit)
    check(noElseInside(true, true) == Unit && noElseInside(false, true) == 2)
    check(noElseWhen(1) == Unit && noElseWhen(3) == Unit)
    check(early(true).isEmpty() && early(false) == listOf("x"))
    check(earlyMutable(true).isEmpty() && earlyMutable(false)[0] + 1 == 2)
    check(Once { 7 }.value == 7)
    return "OK"
}
