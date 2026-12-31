annotation class An(val s: String = "")
class A(@get:An("x") private val a: Int, @get:An private val b: String = "") { fun f() = "$a$b"; @get:An private val c = 3; @get:An("q") private val d: Int get() = c; @get:An val e = d }
class V(@set:An("x") private var a: Int) { fun f() = a++ }
@JvmInline value class W(val i: Int) { @An("w") val j get() = i; @An("k") val W.k get() = i }

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    for (m in A::class.java.declaredMethods.sortedBy { it.name }) println("${m.name} ${m.annotations.toList()}")
    for (m in A::class.java.declaredFields.sortedBy { it.name }) println("${m.name} ${m.annotations.toList()}")
    println(A(1).f())
    for (m in W::class.java.declaredMethods.filter { "annotations" in it.name }.sortedBy { it.name }) println("${m.name} ${m.annotations.filterIsInstance<An>()}")
    val expected = listOf(
        "f []",
        "getD [@An(s=\"q\")]",
        "getE [@An(s=\"\")]",
        "a []",
        "b []",
        "c []",
        "e []",
        "1",
        "getJ\$annotations [@An(s=\"w\")]",
        "getK-Wa-kRSU\$annotations [@An(s=\"k\")]",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
