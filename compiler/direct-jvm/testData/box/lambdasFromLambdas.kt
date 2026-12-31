// WITH_STDLIB
// FILE: p0.kt
package p0

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + f(k.let { { it } }) }

// FILE: p1.kt
package p1

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + f(k.let { { it + n } }) }

// FILE: p2.kt
package p2

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + p(k.let { { it } }) }

// FILE: p3.kt
package p3

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + p(k.let { a -> { it + a } }) }

// FILE: p4.kt
package p4

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + p(m?.let { a -> { it + a } }) }

// FILE: p5.kt
package p5

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + z(m?.let { { it } }) }

// FILE: p6.kt
package p6

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + z(w?.let { { it } }) }

// FILE: p7.kt
package p7

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + p(m?.let { a -> { b -> a + b } }) }

// FILE: p8.kt
package p8

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + t(m?.let { a -> { b: String -> a + b } }) }

// FILE: p9.kt
package p9

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + z(m?.run { { this } }) }

// FILE: p10.kt
package p10

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + z(m?.let { { it } } ?: { "e" }) }

// FILE: p11.kt
package p11

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + z(w?.let { { it } } ?: { "e" }) }

// FILE: p12.kt
package p12

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + p(m?.let { if (it == "m") { { it } } else null }) }

// FILE: p13.kt
package p13

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + z(m?.length?.let { { "$it" } }) }

// FILE: p14.kt
package p14

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + listOf(1).map { z(m?.let { { it } }) } }

// FILE: p15.kt
package p15

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + z(m?.let { x -> x.let { y -> { x + y } } }) }

// FILE: p16.kt
package p16

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + (z(g = m?.let { { it } })) }

// FILE: p17.kt
package p17

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + z(m?.also { }?.let { { it } }) }

// FILE: p18.kt
package p18

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + z((m?.let { { it } })) }

// FILE: p19.kt
package p19

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun p(g: ((String) -> String?)?) = g?.invoke("x")
fun z(g: (() -> String)?) = g?.invoke()
fun <T> t(g: ((String) -> T)?) = g?.invoke("x")
fun probe(): String { val m: String? = "m"; val k = "k"; val w: String? = null; return "" + z(if (m != null) m.let { { it } } else null) }

// FILE: p20.kt
package p20

class C(val n: String)
fun f(g: (C.() -> String?)?) = g?.invoke(C("x"))
fun probe(): String { val m: String? = "m"; return "" + f(m?.let { { it } }) + f(m?.let { { it + n } }) + f(g = m?.let { x -> { x } }) }

// FILE: p21.kt
package p21

fun f(s: (String) -> List<String>) = s("a")
class A<T>(val s: (String) -> List<String>, val t: T)
fun probe(): String { return "" + f(::listOf) + A(::listOf, 1).s("b") + A(s = ::listOf, t = 2).s("c") }

// FILE: p22.kt
package p22

class C(val n: String)
class A<T>(val g: (C.() -> String?)?, val t: T)
fun probe(): String { val m: String? = "m"; return "" + A(m?.let { { it } }, 1).g!!(C("x")) + A(g = m?.let { { it + n } }, t = 1).g!!(C("x")) }

// FILE: p23.kt
package p23

class C(val n: String)
class A<T>(val g: (C.() -> String?)?, val t: C.(String) -> T)
fun mk(m: String?): A<String> = A(m?.let { { it } }, { it })
fun probe(): String { return "" + mk("m").g!!(C("x")) + mk("m").t(C("q"), "z") }

// FILE: p24.kt
package p24

class C(val n: String)
class A<E, T>(val t: C.(String) -> T, val e: C.(List<T>) -> E)
fun <T : Any> each(): C.(List<T>) -> T = { it.single() }
fun mk(): A<String, String> = A({ it }, each())
fun probe(): String { val a = mk(); return "" + a.e(C("x"), listOf(a.t(C("q"), "z"))) }

// FILE: p25.kt
package p25

fun probe() = "" + (1 + with(listOf(1)) { size })

// FILE: p26.kt
package p26

fun probe() = "" + (1 + with("a") { length })

// FILE: p27.kt
package p27

fun probe() = "" + (1 + "a".let { it.length })

// FILE: p28.kt
package p28

fun probe() = "" + (1 + "a".run { length })

// FILE: p29.kt
package p29

fun probe() = "" + (1 + with(listOf("a")) { get(0).length })

// FILE: p30.kt
package p30

fun probe() = "" + (1 + run { 2 })

// FILE: p31.kt
package p31

fun probe() = "" + (1L + with(listOf(1)) { size })

// FILE: p32.kt
package p32

fun probe() = "" + ("x" + with(listOf(1)) { size })

// FILE: p33.kt
package p33

fun probe() = "" + (1 - with(listOf(1)) { size })

// FILE: p34.kt
package p34

fun probe() = "" + (1 + with(listOf(1)) { this.size })

// FILE: p35.kt
package p35

fun probe() = "" + (1 + with(listOf(Any())) { size })

// FILE: p36.kt
package p36

fun probe() = "" + (1 + listOf(Any()).run { size })

// FILE: p37.kt
package p37

fun probe() = "" + (listOf(1) + with(listOf(1)) { this })

// FILE: p38.kt
package p38

fun <T, R> w2(t: T, f: (T) -> R) = f(t)
fun probe() = "" + (1 + with(1) { 2 })

// FILE: p39.kt
package p39

fun <T, R> w2(t: T, f: (T) -> R) = f(t)
fun probe() = "" + (1 + with(1) { toInt() })

// FILE: p40.kt
package p40

fun <T, R> w2(t: T, f: (T) -> R) = f(t)
fun probe() = "" + (1 + 1.run { toInt() })

// FILE: p41.kt
package p41

fun <T, R> w2(t: T, f: (T) -> R) = f(t)
fun probe() = "" + (1 + w2(1, { it }))

// FILE: p42.kt
package p42

fun <T, R> w2(t: T, f: (T) -> R) = f(t)
fun probe() = "" + (1 + with("a") { val x = length; x })

// FILE: p43.kt
package p43

fun probe() = "" + (1 + with(mutableListOf(1)) { add(2); size })

// FILE: p44.kt
package p44

fun probe() = "" + (1 + with(listOf(1 to listOf("a"))) { get(0).second.size })

// FILE: p45.kt
package p45

fun probe() = "" + (listOf(with(listOf(1)) { this }, with(listOf(1L)) { this }))

// FILE: p46.kt
package p46

fun probe() = "" + (maxOf(1, with(listOf(1)) { size }))

// FILE: p47.kt
package p47

fun probe() = "" + (listOf(1).map { it + with(listOf(it)) { size } })

// FILE: p48.kt
package p48

fun probe() = "" + (1 + with(emptyList<Int>()) { size })

// FILE: p49.kt
package p49

fun probe() = "" + (1 + with(if (1 == 1) listOf(1) else listOf(2)) { size })

// FILE: p50.kt
package p50

fun probe() = "" + (1 + with(listOf(1).map { it + 1 }) { size })

// FILE: p51.kt
package p51

fun probe() = "" + (1 + with(listOf(null)) { size })

// FILE: p52.kt
package p52

fun probe() = "" + (1 + with(arrayOf(1)) { size })

// FILE: p53.kt
package p53

fun probe() = "" + (1 + with(mapOf(1 to 2)) { this[1]!! })

// FILE: p54.kt
package p54

fun probe() = "" + (1 + with(listOf(1, 2L)) { get(1).toInt() })

// FILE: p55.kt
package p55

fun probe() = "" + (1 + with(listOf(1.5)) { get(0) })

// FILE: p56.kt
package p56

fun probe() = "" + (1 + with(listOf(listOf(1))) { this[0][0] })

// FILE: p57.kt
package p57

fun probe() = "" + ("a" + listOf(1).let { with(it.first() to it) { first + second.size } })

// FILE: p58.kt
package p58

fun probe() = "" + (arrayOf(with(listOf(1)) { get(0) }).contentToString())

// FILE: p59.kt
package p59

fun probe() = "" + (mapOf(1 to with(listOf(1)) { map { it.toLong() } }))

// FILE: main.kt
fun check(name: String, is_: String, wanted: String) { if (is_ != wanted) throw AssertionError("$name: $is_ instead of $wanted") }

fun box(): String {
    check("p0", "" + p0.probe(), "k")
    check("p1", "" + p1.probe(), "kx")
    check("p2", "" + p2.probe(), "x")
    check("p3", "" + p3.probe(), "xk")
    check("p4", "" + p4.probe(), "xm")
    check("p5", "" + p5.probe(), "m")
    check("p6", "" + p6.probe(), "null")
    check("p7", "" + p7.probe(), "mx")
    check("p8", "" + p8.probe(), "mx")
    check("p9", "" + p9.probe(), "m")
    check("p10", "" + p10.probe(), "m")
    check("p11", "" + p11.probe(), "e")
    check("p12", "" + p12.probe(), "x")
    check("p13", "" + p13.probe(), "1")
    check("p14", "" + p14.probe(), "[m]")
    check("p15", "" + p15.probe(), "mm")
    check("p16", "" + p16.probe(), "m")
    check("p17", "" + p17.probe(), "m")
    check("p18", "" + p18.probe(), "m")
    check("p19", "" + p19.probe(), "m")
    check("p20", "" + p20.probe(), "mmxm")
    check("p21", "" + p21.probe(), "[a][b][c]")
    check("p22", "" + p22.probe(), "mmx")
    check("p23", "" + p23.probe(), "mz")
    check("p24", "" + p24.probe(), "z")
    check("p25", "" + p25.probe(), "2")
    check("p26", "" + p26.probe(), "2")
    check("p27", "" + p27.probe(), "2")
    check("p28", "" + p28.probe(), "2")
    check("p29", "" + p29.probe(), "2")
    check("p30", "" + p30.probe(), "3")
    check("p31", "" + p31.probe(), "2")
    check("p32", "" + p32.probe(), "x1")
    check("p33", "" + p33.probe(), "0")
    check("p34", "" + p34.probe(), "2")
    check("p35", "" + p35.probe(), "2")
    check("p36", "" + p36.probe(), "2")
    check("p37", "" + p37.probe(), "[1, 1]")
    check("p38", "" + p38.probe(), "3")
    check("p39", "" + p39.probe(), "2")
    check("p40", "" + p40.probe(), "2")
    check("p41", "" + p41.probe(), "2")
    check("p42", "" + p42.probe(), "2")
    check("p43", "" + p43.probe(), "3")
    check("p44", "" + p44.probe(), "2")
    check("p45", "" + p45.probe(), "[[1], [1]]")
    check("p46", "" + p46.probe(), "1")
    check("p47", "" + p47.probe(), "[2]")
    check("p48", "" + p48.probe(), "1")
    check("p49", "" + p49.probe(), "2")
    check("p50", "" + p50.probe(), "2")
    check("p51", "" + p51.probe(), "2")
    check("p52", "" + p52.probe(), "2")
    check("p53", "" + p53.probe(), "3")
    check("p54", "" + p54.probe(), "3")
    check("p55", "" + p55.probe(), "2.5")
    check("p56", "" + p56.probe(), "2")
    check("p57", "" + p57.probe(), "a2")
    check("p58", "" + p58.probe(), "[1]")
    check("p59", "" + p59.probe(), "{1=[1]}")
    return "OK"
}
