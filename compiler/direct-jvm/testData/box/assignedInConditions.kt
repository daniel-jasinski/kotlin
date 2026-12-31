// WITH_STDLIB
// FILE: p0.kt
package p0

inline fun find(a: IntArray, x: Int, orElse: () -> Int): Int { for (i in a.indices) if (a[i] == x) return i; return orElse() }
inline fun g(a: IntArray, h: (Int, Int) -> String?): String? {
    var st: Int
    val end: Int
    found@ do {
        var from = 1
        while (true) {
            st = find(a, from, orElse = { break })
            val s = st + 1
            if (s == a.size) return null
            if (a[s] == 9) { end = st + 2; break@found }
            from = s
        }
        if (a.size > 5) return null
        st = find(a, 7, orElse = { return null })
        end = st + 1
    } while (false)
    return h(st, end)
}
fun probe(): String = g(intArrayOf(1, 9)) { a, b -> "$a $b" } + g(intArrayOf(7, 2)) { a, b -> "$a $b" } + g(intArrayOf(2)) { a, b -> "$a $b" }

// FILE: p1.kt
package p1

fun f(s: String): String { val r = s.takeIf { it.length > 2 }?.let { return it + "!" } ?: s; return r + "?" }
fun g(s: Any): String { val r = when (s) { is String -> { s.takeIf { it.length > 2 }?.let { return it } ?: "n" } else -> "e" }; return r }
fun probe(): String = f("abc") + f("a") + g("abc") + g("") + g(1)

// FILE: p2.kt
package p2
import kotlin.coroutines.*

interface P<T> { suspend fun go(t: T): String }
suspend inline fun <reified T : Any> on(crossinline p: (T) -> Boolean = { true }, crossinline b: suspend (T) -> Unit, x: Any) { inner({ it is T && p(it) }) { b(it as T) }(x) }
inline fun inner(crossinline p: (Any) -> Boolean, crossinline b: suspend (Any) -> Unit): suspend (Any) -> Unit = { if (p(it)) b(it) }
fun probe(): String { var r = ""; suspend { on<String>(b = { r += it }, x = "OK"); on<Int>({ it > 1 }, { r += it }, 1) }.startCoroutine(Continuation(EmptyCoroutineContext) { it.getOrThrow() }); return r }

// FILE: p3.kt
package p3
import java.lang.annotation.Repeatable
import java.lang.annotation.Retention
import java.lang.annotation.RetentionPolicy

@Repeatable(Ds::class)
@kotlin.annotation.Repeatable
@Retention(RetentionPolicy.SOURCE)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
annotation class D(val path: String)
@Retention(RetentionPolicy.SOURCE)
@Target(AnnotationTarget.ANNOTATION_CLASS, AnnotationTarget.FUNCTION)
annotation class Ds(vararg val value: D)
@D("a") @D("b") fun f() {}
fun probe(): String = "OK"

// FILE: p4.kt
package p4

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; while (true) { x = 1; break }; return use(x) }

// FILE: p5.kt
package p5

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; while (true) { x = 1; when (n) { 0 -> break; else -> return use(x) } }; return use(x) }

// FILE: p6.kt
package p6

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; l@ for (i in 1..3) { for (j in 1..3) { if (j == i) { x = j; break@l } } }; return use(4) }

// FILE: p7.kt
package p7

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; while (true) { try { c() } finally { x = 1 }; break }; return use(x) }

// FILE: p8.kt
package p8

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; while (true) { try { x = 1; continue } finally { return use(3) } } }

// FILE: p9.kt
package p9

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; while (c()) { x = 1; break }; return use(2) }

// FILE: p10.kt
package p10

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; while (true) { x = 1; val l = { x }; if (c()) return use(l()); return use(l() + 1) } }

// FILE: p11.kt
package p11

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; while (true) { if (c()) { x = 1; break } else { x = 2; break } }; return use(x) }

// FILE: p12.kt
package p12

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; if (c()) { while (true) { x = 1; break } } else x = 3; return use(x) }

// FILE: p13.kt
package p13

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; for (i in 1..3) { if (i > 2) { x = i; break } }; return use(2) }

// FILE: p14.kt
package p14

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; do { if (c()) break; x = 1 } while (false); return use(1) }

// FILE: p15.kt
package p15

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; do { if (c()) { x = 1; break } } while (c()); return use(2) }

// FILE: p16.kt
package p16

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; while (true) { if (c()) continue; x = 1; break }; return use(x) }

// FILE: p17.kt
package p17

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; do { x = 1; break } while (true); return use(x) }

// FILE: p18.kt
package p18

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; while (true) { try { x = 1; break } finally { c() } }; return use(x) }

// FILE: p19.kt
package p19

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; for (i in 1..3) { x = i; return use(x) }; x = 5; return use(x) }

// FILE: p20.kt
package p20

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; while (true) { x = 1; if (c()) return use(x) else throw Exception() } }

// FILE: p21.kt
package p21

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; for (i in 1..3) { do { x = i } while (false); break }; return use(2) }

// FILE: p22.kt
package p22

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; if (false && c()) return "r" else x = 1; return use(x) }

// FILE: p23.kt
package p23

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; if (true && c()) x = 1 else return "z"; return use(x) }

// FILE: p24.kt
package p24

fun probe(): Boolean { return true || return false }

// FILE: p25.kt
package p25

fun probe(): String { if (true || return "x") { } ; return "y" }

// FILE: p26.kt
package p26

fun probe(): String { val b = false && throw Exception(); return b.toString() }

// FILE: p27.kt
package p27

fun probe(): String { while (true) { val b = true || break; return b.toString() } }

// FILE: p28.kt
package p28

fun probe(): String { val s: String? = "a"; (s != null) || return "n"; return s.length.toString() }

// FILE: p29.kt
package p29

fun probe(): String { val s: String? = "a"; false && (s == null) && return "n"; return s.toString() }

// FILE: p30.kt
package p30

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val x: Int; if (false || c()) x = 1 else return "z"; return use(x) }

// FILE: p31.kt
package p31

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val s: Any = "abc"; if (s is String && (false && c())) return s.length.toString(); return "n" }

// FILE: p32.kt
package p32

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { val s: Any = "abc"; if (true || s !is String) return "r"; return s.toString() }

// FILE: p33.kt
package p33

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { return if ((true) || c()) "a" else "b" }

// FILE: p34.kt
package p34

var n = 0
fun c() = n++ < 2
fun use(x: Int) = "$x "
fun probe(): String { while (!(false && c())) { if (n++ > 3) break }; return "$n" }

// FILE: p35.kt
package p35

fun probe(): String { var x: Int; val y: Int; var n = 0; val r: Int? = if (n == 0) 4 else null; if (n < run { x = 1; 5 }) return x.toString() else return "a"; return "z" }

// FILE: p36.kt
package p36

fun probe(): String { var x: Int; val y: Int; var n = 0; val r: Int? = if (n == 0) 4 else null; when (n) { run { x = 1; 0 } if n == 1 -> return "a"; else -> return x.toString() }; return "z" }

// FILE: p37.kt
package p37

fun probe(): String { var x: Int; var n = 0; val r = 0; while (run { x = 1; false } || n++ > 5) { return x.toString() }; return "q" }

// FILE: p38.kt
package p38

fun probe(): String { var x: Int; var n = 0; val r = 0; if (run { x = 1; false } || n++ > 5) { return "a" } else { return x.toString() } }

// FILE: p39.kt
package p39

fun probe(): String { var x: Int; var n = 0; val r = 0; if (run { x = 1; false } || n++ > 5) return "a"; return x.toString() }

// FILE: p40.kt
package p40

fun probe(): String { var x: Int; var n = 0; val r = 0; if (run { x = 1; false } || n++ > 5) return x.toString(); return "b" }

// FILE: p41.kt
package p41

fun probe(): String { var x: Int; var n = 0; val r = 0; while (run { x = 1; false } || n++ > 5) { }; return x.toString() }

// FILE: p42.kt
package p42

fun probe(): String { var x: Int; val y: Int; var n = 0; val r: Int? = if (n == 0) 4 else null; if (n in run { x = 1; 5 }..9) return "a" else return x.toString(); return "z" }

// FILE: p43.kt
package p43

fun probe(): String { var x: Int; val y: Int; var n = 0; val r: Int? = if (n == 0) 4 else null; if (n in 1..run { x = 1; 5 }) return "a" else return x.toString(); return "z" }

// FILE: p44.kt
package p44

fun probe(): String { var x: Int; val y: Int; var n = 0; val r: Int? = if (n == 0) 4 else null; when { n++ > 2 -> return "a"; run { x = 1; false } -> return "a"; else -> return x.toString() }; return "z" }

// FILE: p45.kt
package p45

fun probe(): String { var c = 3; while (c-- > 0); return c.toString() }

// FILE: p46.kt
package p46

fun probe(): String { var x: Int; val r = java.io.StringReader("abc"); var o = ""; while (r.read().also { x = it } != -1) o += x.toChar(); return o }

// FILE: p47.kt
package p47

fun probe(): String { var x: Int; val r = java.io.StringReader("abc"); var o = ""; while (r.read().also { x = it } != -1) o += x.toChar(); return o + x }

// FILE: p48.kt
package p48

fun probe(): String { var x: String?; val r = java.io.StringReader("a\nb").buffered(); var o = 0; while (r.readLine().also { x = it } != null) o += x!!.length; return o.toString() }

// FILE: p49.kt
package p49

fun probe(): String { var x: Int; while (run { x = 1; x > 1 }) { }; return x.toString() }

// FILE: p50.kt
package p50

fun probe(): String { var x: Int; var n = 0; do { n++ } while (run { x = n; n < 5 }); return x.toString() }

// FILE: p51.kt
package p51

fun probe(): String { var i: Int; var s = 0; var c = 2; while (c-- > 0) { i = 1; while (true) { if (i >= 10) { break }; s += i; i++ } }; return s.toString() }

// FILE: p52.kt
package p52

fun probe(): String { var x: Int; val y: Int; var n = 0; while (run { x = 1; n++ < 3 }) { if (n == 2) { y = 1; break } }; return x.toString() }

// FILE: p53.kt
package p53

fun probe(): String { var x: String?; var n = 0; while (run { x = "a"; n++ < 2 }) { x = null; if (n == 2) break }; return x.toString() }

// FILE: p54.kt
package p54

class A(var n: Int) { val x: Int; init { while (n-- > 0) { }; while (n++ < 3) { if (n == 2) break }; x = n } }
fun probe() = A(3).x.toString()

// FILE: p55.kt
package p55

fun probe(): String { val s: String? = "a"; s != null || return "n"; return s.length.toString() }

// FILE: p56.kt
package p56

fun probe(): String { val s: String? = "a"; s == null && return "n"; return s.length.toString() }

// FILE: p57.kt
package p57

fun probe(): String { val s: Any = "a"; s !is String && return "n"; return s.length.toString() }

// FILE: p58.kt
package p58

fun probe(): String { val s: Any = "a"; (s is String && s.length == 1) || return "n"; return s.length.toString() }

// FILE: p59.kt
package p59

fun probe(): String { val s: Any = "a"; if (s is String || return "n") return s.length.toString(); return "z" }

// FILE: p60.kt
package p60

fun f(s: String?): Int { val r = s?.let { return it.length } ?: 5; return r + (s?.length ?: 9) }
fun probe() = "${f(null)} ${f("a")}"

// FILE: p61.kt
package p61

fun f(s: String?): Any? = s?.let { return it.length } ?: listOf(1)
fun probe() = "${f(null)} ${f("a")}"

// FILE: p62.kt
package p62

fun f(s: String?): Any? { val y: Int; val x = s?.let { y = 1; return y } ?: 3; y = 2; return y + x }
fun probe() = "${f(null)} ${f("a")}"

// FILE: p63.kt
package p63

fun g(): Nothing? = null
fun probe() = "${g() ?: 1} ${g() ?: "a"}"

// FILE: p64.kt
package p64

fun f(s: String?): Any? { val x = s?.let { return it.length } ?: { 3 }; return x() }
fun probe() = "${f(null)} ${f("a")}"

// FILE: p65.kt
package p65

fun f(s: String?): Any? = s?.length?.let { return it } ?: s?.let { return 1 } ?: "z"
fun probe() = "${f(null)} ${f("a")}"

// FILE: p66.kt
package p66

val r: ((Int, Int) -> Int)? by lazy { { a, b -> a + b } }
fun probe() = r!!(1, 2).toString()

// FILE: p67.kt
package p67

val r: ((Int, Int) -> Int)? by lazy { try { { a, b -> a + b } } catch (e: Exception) { null } }
fun probe() = r!!(1, 2).toString()

// FILE: p68.kt
package p68

fun probe(): String { val f = run { try { { a: Int, b: Int -> a * b } } catch (e: Exception) { null } }; return f?.invoke(3, 4).toString() }

// FILE: p69.kt
package p69

val r: ((Int, Int) -> Int)? by lazy { when (1) { 1 -> { a, b -> a + b }; else -> null } }
fun probe() = r!!(1, 2).toString()

// FILE: main.kt
fun check(name: String, is_: String, wanted: String) { if (is_ != wanted) throw AssertionError("$name: $is_ instead of $wanted") }

fun box(): String {
    check("p0", "" + p0.probe(), "0 20 1null")
    check("p1", "" + p1.probe(), "abc!a?abcne")
    check("p2", "" + p2.probe(), "OK")
    check("p3", "" + p3.probe(), "OK")
    check("p4", "" + p4.probe(), "1 ")
    check("p5", "" + p5.probe(), "1 ")
    check("p6", "" + p6.probe(), "4 ")
    check("p7", "" + p7.probe(), "1 ")
    check("p8", "" + p8.probe(), "3 ")
    check("p9", "" + p9.probe(), "2 ")
    check("p10", "" + p10.probe(), "1 ")
    check("p11", "" + p11.probe(), "1 ")
    check("p12", "" + p12.probe(), "1 ")
    check("p13", "" + p13.probe(), "2 ")
    check("p14", "" + p14.probe(), "1 ")
    check("p15", "" + p15.probe(), "2 ")
    check("p16", "" + p16.probe(), "1 ")
    check("p17", "" + p17.probe(), "1 ")
    check("p18", "" + p18.probe(), "1 ")
    check("p19", "" + p19.probe(), "1 ")
    check("p20", "" + p20.probe(), "1 ")
    check("p21", "" + p21.probe(), "2 ")
    check("p22", "" + p22.probe(), "1 ")
    check("p23", "" + p23.probe(), "1 ")
    check("p24", "" + p24.probe(), "true")
    check("p25", "" + p25.probe(), "y")
    check("p26", "" + p26.probe(), "false")
    check("p27", "" + p27.probe(), "true")
    check("p28", "" + p28.probe(), "1")
    check("p29", "" + p29.probe(), "a")
    check("p30", "" + p30.probe(), "1 ")
    check("p31", "" + p31.probe(), "n")
    check("p32", "" + p32.probe(), "r")
    check("p33", "" + p33.probe(), "a")
    check("p34", "" + p34.probe(), "5")
    check("p35", "" + p35.probe(), "1")
    check("p36", "" + p36.probe(), "1")
    check("p37", "" + p37.probe(), "q")
    check("p38", "" + p38.probe(), "1")
    check("p39", "" + p39.probe(), "1")
    check("p40", "" + p40.probe(), "b")
    check("p41", "" + p41.probe(), "1")
    check("p42", "" + p42.probe(), "1")
    check("p43", "" + p43.probe(), "0")
    check("p44", "" + p44.probe(), "1")
    check("p45", "" + p45.probe(), "-1")
    check("p46", "" + p46.probe(), "abc")
    check("p47", "" + p47.probe(), "abc-1")
    check("p48", "" + p48.probe(), "2")
    check("p49", "" + p49.probe(), "1")
    check("p50", "" + p50.probe(), "5")
    check("p51", "" + p51.probe(), "90")
    check("p52", "" + p52.probe(), "1")
    check("p53", "" + p53.probe(), "null")
    check("p54", "" + p54.probe(), "2")
    check("p55", "" + p55.probe(), "1")
    check("p56", "" + p56.probe(), "1")
    check("p57", "" + p57.probe(), "1")
    check("p58", "" + p58.probe(), "1")
    check("p59", "" + p59.probe(), "1")
    check("p60", "" + p60.probe(), "14 1")
    check("p61", "" + p61.probe(), "[1] 1")
    check("p62", "" + p62.probe(), "5 1")
    check("p63", "" + p63.probe(), "1 a")
    check("p64", "" + p64.probe(), "3 1")
    check("p65", "" + p65.probe(), "z 1")
    check("p66", "" + p66.probe(), "3")
    check("p67", "" + p67.probe(), "3")
    check("p68", "" + p68.probe(), "12")
    check("p69", "" + p69.probe(), "3")
    return "OK"
}
