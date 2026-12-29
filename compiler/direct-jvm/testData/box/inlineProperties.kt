// WITH_STDLIB
val log = StringBuilder()

inline val one: Int get() = 1
var mixed: Int
    inline get() = 5
    set(v) { log.append("set$v;") }
inline val String.last get() = this[length - 1]
inline var word: String
    get() = "w"
    set(v) { log.append(v).append(';') }
private inline val sum get() = one + mixed
inline val <T : Any> List<T>.head: T? get() { for (i in this) return i; return null }
inline val (() -> Int).twice get() = this() + this()

@PublishedApi internal fun next(n: Int) = n + 1
@PublishedApi internal class Held(@PublishedApi internal val v: Int) { @PublishedApi internal fun read() = v }
inline fun use(b: (Int) -> Int) = b(Held(3).read() + next(1))

class C {
    val b = 2
    inline val a get() = b + 1
    inline var d: Int
        get() = 1
        set(v) { log.append("d$v;") }

    companion object {
        inline val e get() = "e"
        @JvmStatic inline val s get() = 1
    }
}

@JvmInline value class V(val i: Int) { inline val double get() = V(i * 2) }
object O { @PublishedApi internal const val K = 7; inline val k get() = K }

fun box(): String {
    check(one + mixed + sum == 12)
    mixed = 3
    mixed++
    word += "q"
    C().d++
    check(log.toString() == "set3;set6;wq;d2;") { log }
    check("abc".last == 'c' && listOf(1).head == 1 && emptyList<Int>().head == null)
    check({ 4 }.twice == 8 && use { it * 2 } == 10)
    check(C().a == 3 && C.e + C.s == "e1" && V(2).double == V(4) && O.k == 7)
    check(::one.get() == 1)
    return "OK"
}
