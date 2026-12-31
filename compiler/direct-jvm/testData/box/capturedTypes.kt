class Tok<T>(val s: String) { fun name(x: T) = s; override fun toString() = "T" + s }
class Key<A>(val t: Tok<in A>) { override fun toString() = "K" + t.s; fun use(f: (A) -> String) = f; fun wh() = "w" }
class K2<A, B>(val t: Tok<in A>, val u: Tok<out B>, val z: String? = null) { val n get() = t.s + u.s + z }
data class Q<C, A, T : Any>(val c: Tok<in C>, val a: Tok<in A>, val t: Tok<out T>, val tag: Any?)
fun <A> fl(t: Tok<in A>): List<A> = ArrayList<A>()
fun <A> ff(t: Tok<in A>): (A) -> String = { "ff" + t.s }
fun <A> two(t: Tok<in A>, u: Tok<in A>): Key<A> = Key(t)
fun <A, R> lam(t: Tok<in A>, r: R, f: (A?, R) -> String) = f(null, r)
fun <C, A, T : Any> Q<C, A, T>.ext(): String = "$tag"
fun <A> set(t: Tok<in A>, m: MutableMap<Q<*, *, *>, String>) { m[Q(t, t, Tok<String>("s"), 1)] = "v" }
fun fac(a: Tok<*>, b: Tok<out Any>): String { val q = Q(a, a, b, "tg"); return q.ext() + q.c.s + q.t.s }
fun q(k: Tok<*>, kn: Tok<out Number>, ki: Tok<in Int>, kk: Key<*>, qq: Q<*, *, *>): String {
  val a = Key(k); val b = Key(kn); val c = Key(ki); val d = K2(k, k); val e = two(k, kn); val f = Key(kk.t)
  val c0: Key<*> = Key(k); val l = fl(k); val g = Q(qq.c, qq.a, qq.t, qq.tag); val m = HashMap<Q<*, *, *>, String>(); m[Q(qq.a, qq.c, qq.t, null)] = "x"
  val h: Key<out Any?> = if (k.s == "k") Key(k) else Key(kn)
  return "$a$b$c${d.n}$e$f$c0${l.size}${l.isEmpty()}$g${m.values}$h" + lam(k, 3) { x, y -> "$x$y" } + a.wh() + c.use { it.toString() }(5) + (g == qq) + Key(k).t.s + listOf(Key(k), Key(kn))
}
class Kv<in C, in A, out T : Any>(val c: Tok<in C>, val a: Tok<in A>, val t: Tok<out T>, val tag: Any?)
class Bi<C, A, T : Any>(val x: String)
class Cb { fun <C : Any, A, T : Any> bind(key: Kv<C, A, T>, b: Bi<in C, in A, out T>?, o: Boolean? = null) = key.c.s + key.a.s + key.t.s + b?.x + o; fun <C, A> only(key: Kv<C, A, Any>) = key.a.s }
fun bb(q: Q<*, *, *>, b: Bi<*, *, *>, cb: Cb) = cb.bind(Kv(q.c, q.a, q.t, 1), b) + cb.only(Kv(q.c, q.a, q.t, 1)) + cb.bind(key = Kv(q.a, q.c, q.t, tag = 2), null, true)

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    println(bb(Q<Int, String, Any>(Tok("c"), Tok("a"), Tok("t"), 9), Bi<Int, Int, Int>("b"), Cb()))
    println(q(Tok<String>("k"), Tok<Int>("n"), Tok<Any>("i"), Key(Tok<String>("kk")), Q<Int, String, Any>(Tok("c"), Tok("a"), Tok("t"), 9)))
    println(fac(Tok<Int>("1"), Tok<Int>("2")))
    println(ff(Tok<Int>("z"))(3))
    val expected = listOf(
        "catbnullaactnulltrue",
        "KkKnKikknullKkKkkKk0trueQ(c=Tc, a=Ta, t=Tt, tag=9)[x]Kknull3w5truek[Kk, Kn]",
        "tg12",
        "ffz",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
