// WITH_STDLIB
interface Sink<in I> { fun put(i: I): String }
class Named(val f: String) : Sink<Any?> { override fun put(i: Any?) = "$f$i" }
class Q { fun a() = 1 }
class R { fun b() = 2 }

fun both(a: Sink<String>, b: Sink<CharSequence>) = listOf(a, b)
fun <T> Sink<T>.given(f: T.() -> Int) = f
fun pick(a: (Q) -> Int, b: (Any) -> Int, c: Boolean) = (if (c) a else b)(Q())
fun stars(a: List<Class<*>>, b: List<Class<out Number>>) = listOf(a, b)
fun pairs(a: Map.Entry<String, Int>, b: Pair<String, Int>) = listOf(a, b)

interface A<T>
interface B<T> : A<T> { val q: T }
class C<T>(override val q: T) : B<T>
fun bare(c: A<out Int>) = if (c is B) c.q + 1 else -1
fun cast(c: A<out Int>?) = (c as? B)?.q
interface Sym
interface Call<S : Any, L : List<S>> { val m: S }
interface FCall<S : Any> : Call<S, List<S>> { val q: S }
fun any(c: Call<*, *>) = if (c is FCall) c.q else c.m

fun box(): String {
    if (both(Named("a"), Named("b")).map { it.put("!") } != listOf("a!", "b!")) return "contravariant"
    if (pick({ it.a() }, { 3 }, true) + pick({ it.a() }, { 3 }, false) != 4) return "functions"
    if (stars(listOf(String::class.java), listOf(Int::class.java)).flatten().size != 2) return "projections"
    if (pairs(mapOf("a" to 1).entries.first(), "b" to 2).size != 2) return "unrelated"
    if (bare(C(1)) != 2 || bare(object : A<Int> {}) != -1 || cast(C(5)) != 5 || cast(null) != null) return "bare type"
    val call = object : FCall<String> { override val m = "m"; override val q = "q" }
    if (any(call) != "q") return "bare type of a projection"
    return "OK"
}
