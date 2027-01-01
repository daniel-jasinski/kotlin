// WITH_STDLIB
class C(val p: List<String>) { fun isPublic() = true }
fun f(c: C?): String {
    val isPublic = c?.isPublic() ?: false
    if (!isPublic) { return "null" }
    return c.p.first()
}
fun g(c: C?): String {
    val ok = c != null && c.p.size == 1
    if (!ok) throw IllegalStateException()
    return c.p.first()
}
fun box(): String = if (f(null) == "null" && g(C(listOf("x"))) == "x") f(C(listOf("OK"))) else "fail"
fun h(c: C?): Int {
    if (c?.isPublic() ?: false) return c.p.size
    if (!(c?.isPublic() ?: true)) return c.p.size
    return if ((c?.isPublic() ?: false) && c.p.isEmpty()) 1 else 2
}
fun i(c: C?): Int { val no = c?.isPublic() ?: true; return if (!no) c.p.size else 5 }
