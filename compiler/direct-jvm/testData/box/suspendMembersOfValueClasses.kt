import kotlin.coroutines.*

interface Sink { suspend fun writeTo(s: StringBuilder): Int; suspend fun twice(s: StringBuilder): Int = writeTo(s) + writeTo(s) }
interface Maker<T> { suspend fun make(x: T): T }
var next: Continuation<Unit>? = null
suspend fun pause() = suspendCoroutine<Unit> { next = it }
suspend fun later(x: Int): Int { pause(); return x + 1 }
@JvmInline value class Bytes(val s: String) : Sink {
    override suspend fun writeTo(s: StringBuilder): Int { s.append(this.s); val n = later(3); s.append(this.s.length + n); return n }
    suspend fun tail(x: Int): Int = later(x)
    private suspend fun hidden(): Bytes { later(1); return this }
    suspend fun both(): Bytes { val a = hidden(); return Bytes(a.s + s) }
    suspend fun lam(): Int { val f: suspend () -> Int = { later(s.length) }; return f() + 1 }
    suspend fun dflt(x: Int = s.length, y: Long = 2L): Long { pause(); return x + y + s.length }
    suspend inline fun inl(f: (String) -> Int): Int { pause(); return f(s) + later(0) }
    suspend fun safe(): String = try { pause(); throw IllegalStateException(s) } catch (e: IllegalStateException) { pause(); e.message + s } finally { pause() }
    suspend fun <T> gen(x: T): List<T> { pause(); return listOf(x) }
    fun plain() = s
    companion object { suspend fun make(n: Int): Bytes { later(n); return Bytes("m$n") } }
}
@JvmInline value class Num(val i: Int) : Maker<Num> {
    suspend fun more(b: Long, n: Num): Num { val k = later(i); return Num(k + b.toInt() + n.i) }
    override suspend fun make(x: Num): Num { pause(); return Num(x.i * i) }
    suspend fun Num.ext(): Int { pause(); return i * 10 + this@Num.i }
    suspend fun callExt(o: Num) = o.ext()
}
@JvmInline value class Wide(val l: Long) { suspend fun f(a: Int, d: Double): Double { pause(); val x = l + a; pause(); return x + d } ; suspend fun nul(): Wide? { pause(); return if (l > 1) this else null } }
@JvmInline value class Opt(val o: String?) { suspend fun f(): Opt { pause(); return this }; suspend fun g(): String? { pause(); return o } }
fun run(name: String, block: suspend () -> Any?) {
    var result: Result<Any?>? = null
    block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
    while (next != null) { val c = next!!; next = null; c.resume(Unit) }
    println(name + " " + result)
}

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    run("w") { val s = StringBuilder(); val n = Bytes("ab").writeTo(s); "$s $n" }
    run("wi") { val s = StringBuilder(); val k: Sink = Bytes("ab"); "${k.writeTo(s)} ${k.twice(s)} $s" }
    run("tw") { Bytes("q").twice(StringBuilder()) }
    run("t") { Bytes("a").tail(4) }
    run("b") { Bytes("xy").both() }
    run("bs") { Bytes("xy").both().s }
    run("l") { Bytes("xyz").lam() }
    run("d") { Bytes("xyz").dflt() + Bytes("a").dflt(y = 5) }
    run("i") { Bytes("xyz").inl { it.length * 100 } }
    run("s") { Bytes("e").safe() }
    run("g") { Bytes("e").gen(1.5) }
    run("c") { Bytes.make(3) }
    run("m") { Num(3).more(4L, Num(5)) }
    run("mk") { Num(3).make(Num(4)) }
    run("mi") { val m: Maker<Num> = Num(3); m.make(Num(6)) }
    run("e") { Num(3).callExt(Num(4)) }
    run("wd") { Wide(4L).f(1, 0.5) }
    run("n1") { Wide(4L).nul() }
    run("n2") { Wide(0L).nul() }
    run("o1") { Opt(null).f() }
    run("o2") { Opt("x").f().o }
    run("o3") { Opt(null).g() }
    val r: suspend (Bytes, Int) -> Int = Bytes::tail
    run("r") { r(Bytes("z"), 6) }
    val q = Bytes("zz")::tail
    run("q") { q(7) }
    val expected = listOf(
        "w Success(ab6 4)",
        "wi Success(4 8 ab6ab6ab6)",
        "tw Success(8)",
        "t Success(5)",
        "b Success(Bytes(s=xyxy))",
        "bs Success(xyxy)",
        "l Success(5)",
        "d Success(15)",
        "i Success(301)",
        "s Success(ee)",
        "g Success([1.5])",
        "c Success(Bytes(s=m3))",
        "m Success(Num(i=13))",
        "mk Success(Num(i=12))",
        "mi Success(Num(i=18))",
        "e Success(43)",
        "wd Success(5.5)",
        "n1 Success(Wide(l=4))",
        "n2 Success(null)",
        "o1 Success(Opt(o=null))",
        "o2 Success(x)",
        "o3 Success(null)",
        "r Success(7)",
        "q Success(8)",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
