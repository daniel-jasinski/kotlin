// WITH_STDLIB
interface M<in A> { fun ok(a: A): Boolean; val name: String }

inline fun <reified T> isA(vararg x: T, text: String) = object : M<Any?> {
    private val all = x.toList()
    override val name = "$text ${T::class.simpleName} $all"
    override fun ok(a: Any?) = a is T && all.none { it == a && it !is T }
}

inline fun <reified T : Any> by(crossinline f: (T) -> String) = object : M<Any> {
    override val name get() = T::class.simpleName!!
    override fun ok(a: Any) = if (a is T) f(a).isNotEmpty() else false
}

inline fun <reified T, reified U> both(t: T, u: U) = listOf(isA<T>(t, text = "t"), isA<U>(u, text = "u"), object : M<Any?> {
    override val name = "both"
    val inner = object : M<Any?> { override val name = "in"; override fun ok(a: Any?) = a is T || a is U }
    override fun ok(a: Any?) = inner.ok(a) && listOf(a).all { it is T || it is U }
})

inline fun <reified T> plain(x: T): M<Any?> = object : M<Any?> { override val name = "p$x"; override fun ok(a: Any?) = a == x }
inline fun <reified T> lambda(): (Any?) -> Boolean { val f = { a: Any? -> isA<T>(text = "l").ok(a) }; return f }

class Host {
    private val s = "s"
    fun self() = isA<Host>(this, text = s).ok(this)
    inner class Inner { val m = by<String> { it + s } }
}

inline fun <reified T> elements(n: Int): M<Any?> = object : M<Any?> {
    override val name = arrayOfNulls<T>(n).javaClass.simpleName
    override fun ok(a: Any?) = (a as? T) != null
}

fun box(): String {
    val i = isA<Int>(1, 2, text = "x")
    if ("${i.name} ${i.ok(1)} ${i.ok("")}" != "x Int [1, 2] true false") return "one argument: ${i.name}"
    val s = by<String> { it.trim() }
    if ("${s.name} ${s.ok(" ")} ${s.ok("a")} ${s.ok(1)}" != "String false true false") return "inlined lambda: ${s.name}"
    val two = both(1, "").map { "${it.name} ${it.ok(1)} ${it.ok("")} ${it.ok(null)}" }
    if (two != listOf("t Int [1] true false false", "u String [] false true false", "both true true false")) return "two arguments: $two"
    val open = both<Long?, Char>(null, 'c').map { "${it.name} ${it.ok(1L)} ${it.ok(null)}" }
    if (open != listOf("t Long [null] true true", "u Char [c] false false", "both true true")) return "nullable argument: $open"
    if (!plain(2).ok(2) || plain(2).ok("2")) return "unused argument"
    if (!lambda<Int>()(1) || lambda<Int>()("")) return "class in a lambda"
    if (!Host().self() || !Host().Inner().m.ok("x")) return "class around"
    if (elements<Int>(1).name + elements<String>(1).ok(1) + elements<String>(1).ok("") != "Integer[]falsetrue") return "array"
    return "OK"
}
