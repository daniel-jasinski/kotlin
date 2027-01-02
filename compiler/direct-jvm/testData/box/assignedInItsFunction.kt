// WITH_STDLIB
// Inside a function or lambda that assigns a variable from around it, what is known of the variable counts until the next assignment.
fun later(b: () -> Unit) = b()

fun tested(): String {
    var f: String? = null
    var r = ""
    fun c(e: String) { if (f == null) f = e else r += f.length }
    c("a"); c("b")
    return "$r $f"
}

fun testedInLambdas(): String {
    var f: String? = null
    var r = ""
    fun c(e: String) { e.let { x -> if (f == null) f = x else r += f.length } }
    c("ab"); c("b")
    var g: String? = null
    val d = { e: String -> if (g == null) g = e else r += g.length }
    d("c"); d("d")
    return "$r $f $g"
}

fun testedOnceMore(): String {
    var f: String? = null
    var r = ""
    fun c(e: String) { later { if (f == null) f = e else r += f.length } }
    c("abc"); c("b")
    return "$r $f"
}

fun assigned(): String {
    var f: String? = null
    var r = ""
    fun c(e: String) { f = e; r += f.length; listOf(1).forEach { r += f.length } }
    c("a")
    return "$r $f"
}

fun assignedInLoops(): String {
    var r = ""
    for (i in 1..2) { var f: String? = null; fun c(e: String) { f = e; r += f.length }; c("a"); r += f }
    var g: String? = null
    for (i in 1..2) { fun c(e: String) { if (g == null) g = e else r += g.length }; c("abc") }
    return r
}

fun returned(): String {
    var f: String? = null
    var r = ""
    fun c(e: String) { if (f == null) { f = e; return }; r += f.length }
    c("a"); c("b")
    return "$r $f"
}

fun tried(): String {
    var f: String? = null
    var r = ""
    fun c(e: String) { f = e; try { r += f.length } finally { r += f.length } }
    c("a")
    return "$r $f"
}

fun otherType(): String {
    var k: Any = 1
    var r = ""
    fun c() { k = "q"; if (k is String) r += k.length }
    c()
    return "$r $k"
}

fun copied(): String {
    var f: String? = null
    var r = ""
    fun c() { if (r == "") { f = "q"; r = "1"; return }; val n = f; if (n != null) r += n.length }
    c(); c()
    return "$r $f"
}

fun collected(): String {
    var failure: Throwable? = null
    fun attempt(b: () -> Unit) { try { b() } catch (e: Throwable) { if (failure == null) failure = e else failure.addSuppressed(e) } }
    attempt { error("a") }; attempt { }; attempt { error("b") }
    return failure!!.let { it.message + it.suppressed.map { s -> s.message } }
}

fun box(): String {
    val all = listOf(tested(), testedInLambdas(), testedOnceMore(), assigned(), assignedInLoops(), returned(), tried(), otherType(), copied(), collected())
    val expected = listOf("1 a", "21 ab c", "3 abc", "11 a", "1a1a3", "1 a", "11 a", "1 q", "11 q", "a[b]")
    return if (all == expected) "OK" else "$all"
}
