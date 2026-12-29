// WITH_STDLIB
class A(val s: String)

context(a: A) fun plain() = a.s
context(a: A, _: List<String>) fun Int.extension(x: String = a.s, y: Int = this) = a.s + this + x + y
context(a: A) inline fun <reified T> reified(b: () -> T) = a.s + b() + T::class.simpleName
context(a: A) tailrec fun Int.tail(n: Int): String = if (n == 0) a.s + this else (this + 1).tail(n - 1)
context(a: A) operator fun Int.invoke() = plain() + this
context(n: Number) fun kind() = "number"
context(s: String) fun other() = s

context(a: A) val text get() = a.s
context(a: A, _: String) var Int.stored: String
    get() = a.s + this + last
    set(v) { last = a.s + this + v }
var last = ""
context(a: T) val <T> List<T>.same get() = this[0] == a

@JvmInline value class V(val value: Int) {
    context(a: A) fun member(b: Int = value) = a.s + b + value
    context(prefix: String) val value: String get() = prefix
}

interface I {
    context(a: A) val q: String
    context(a: A) fun String.r(b: Int = 1): String = a.s + this + b
}
class J : I { context(b: A) override val q get() = b.s + "J" }

class Holder {
    context(a: A) private val hidden get() = a.s
    context(a: A) fun later() = { hidden + text }
}

fun taking(f: context(A, String) Int.(Long) -> String) = context(A("q"), "s") { 1.f(2L) }
fun given(f: context(A) (Int) -> String) = f(A("z"), 3)

context(outer: A) fun nearest() = context(A("in")) { plain() } + plain()

context(a: A) fun checks(): String {
    if (plain() != "a" || text != "a") return "plain"
    context(listOf("l")) {
        if (5.extension() != "a5a5" || 5.extension(y = 1, x = "p") != "a5p1") return "defaults"
    }
    if (reified { 5 } != "a5Int") return "reified"
    if (1.tail(3) != "a4") return "tail"
    if (7() != "a7") return "invoke"
    if (context(1) { kind() } != "number" || context(1, "t") { other() } != "t") return "kinds"
    context("") {
        4.stored = "x"
        if (last != "a4x") return "setter"
        2.stored += "y"
        if (last != "a2a2a4xy") return "assignment " + last
    }
    if (!context(3) { listOf(3).same }) return "generic"
    if (V(3).member() != "a33" || V(3).member(1) != "a13" || V(3).value != 3) return "value class"
    if (J().q != "aJ" || J().run { "r".r() + "r".r(3) } != "ar1ar3") return "interface"
    if (Holder().later()() != "aa") return "private"
    if (nearest() != "ina") return "nearest"
    return "OK"
}

fun box(): String {
    if (taking { this.toString() + it + contextOf<A>().s + contextOf<String>() } != "12qs") return "lambda"
    if (given { contextOf<A>().s + it } != "z3") return "value"
    return with(A("a")) { checks() }
}
