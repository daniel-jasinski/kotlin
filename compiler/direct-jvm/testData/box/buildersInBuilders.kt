// WITH_STDLIB
// FILE: p0.kt
package p0

fun probe() = buildList { listOf(1, 2).flatMap { listOf(it, it) }.forEach { add(it) } }.toString()

// FILE: p1.kt
package p1

fun probe() = buildList { add("a"); add(listOf(1, 2).sumOf { it * 2L }.toString()) }.toString()

// FILE: p2.kt
package p2

fun probe() = buildList { add(1); val s = listOf(1, 2).sumOf { x -> x + this.size }; add(s) }.toString()

// FILE: p3.kt
package p3

fun probe() = buildList { val s = listOf(1, 2).flatMap { x -> add(x); listOf(x) }; addAll(s) }.toString()

// FILE: p4.kt
package p4

fun probe() = buildList { val s = listOf(1, 2).flatMap { x -> add(x); sequenceOf(x) }; add(s.size) }.toString()

// FILE: p5.kt
package p5

fun probe() = sequence { yieldAll(listOf(1, 2).flatMap { x -> yield(x * 5); listOf(x) }) }.toList().toString()

// FILE: p6.kt
package p6

fun probe() = buildList { add(listOf(1, 2).sumOf { add(null); it.toDouble() }) }.toString()

// FILE: p7.kt
package p7

class B<T> { var l: T? = null; fun s(t: T) { l = t }; fun g(): T = l!! }
fun <T> b(f: B<T>.() -> Unit) = B<T>().apply(f)
fun probe() = b { s(listOf(3).sumOf { it + 1 }) }.g().toString()

// FILE: p8.kt
package p8

class B<T> { var l: T? = null; fun s(t: T) { l = t }; fun g(): T = l!! }
fun <T> b(f: B<T>.() -> Unit) = B<T>().apply(f)
fun probe() = b { listOf(3).sumOf { s("a"); it + 1 } }.g().length.toString()

// FILE: p9.kt
package p9

fun probe() = buildList { listOf(1, 2).maxOf { add(it); it.toLong() }.let { add(it.toInt()) } }.toString()

// FILE: p10.kt
package p10

fun probe() = buildMap { put("b", 1); put("c", 2) }.toString()

// FILE: p11.kt
package p11

fun probe() = buildMap { put("b", 1); listOf(1).forEach { put("q", it) } }.toString()

// FILE: p12.kt
package p12

fun probe() = buildMap { put("b", 1); listOf(1).forEach { x -> x.let { put("q", it) } } }.toString()

// FILE: p13.kt
package p13

fun probe() = buildMap { listOf(1).forEach { x -> x.let { put("q", it) } } }.toString()

// FILE: p14.kt
package p14

fun probe() = buildMap { remove("a"); put("a", 1) }.toString()

// FILE: p15.kt
package p15

fun probe() = buildMap { put("a", 1); get("a") }.toString()

// FILE: p16.kt
package p16

fun probe() = buildMap { get("a"); put("a", 1) }.toString()

// FILE: p17.kt
package p17

fun probe() = buildList { getOrNull(0); add("") }.toString()

// FILE: p18.kt
package p18

fun probe() = buildList { add(""); first(); last() }.toString()

// FILE: p19.kt
package p19

fun probe() = buildList { add(""); firstOrNull()?.length }.toString()

// FILE: p20.kt
package p20

fun probe() = buildList { add(""); get(0).length; size }.toString()

// FILE: p21.kt
package p21

fun probe() = buildMap { put("b", 1); put("c", null) }.toString()

// FILE: p22.kt
package p22

fun probe() = buildMap { if (size == 0) put("b", 1) else put("b", 2) }.toString()

// FILE: p23.kt
package p23

fun probe() = buildMap { listOf(1).map { put("b", it) } }.toString()

// FILE: p24.kt
package p24

fun probe() = buildMap { run { put("b", 1) } }.toString()

// FILE: p25.kt
package p25

fun probe() = buildMap { try { put("b", 1) } catch (e: Exception) { put("c", 1) } }.toString()

// FILE: p26.kt
package p26

fun probe() = buildMap { put("b", 1)?.let { put("c", it + 1) }; put("b", 1)?.let { put("c", it + 1) } }.toString()

// FILE: p27.kt
package p27

fun probe() = buildMap { "a".let { put(it, 1) }; Unit }.toString()

// FILE: p28.kt
package p28

fun probe() = buildMap { mapOf("a" to 1).forEach { (k, v) -> put(k, v) } }.toString()

// FILE: p29.kt
package p29

class B<T : Any> { var l: T? = null; fun s(t: T): T { l = t; return t }; fun g(): T = l!! }
fun <T : Any> b(f: B<T>.() -> Unit) = B<T>().apply(f)
fun probe() = b { s(1); g(); s(2) }.g().toString()

// FILE: p30.kt
package p30

class B<T : Any> { var l: T? = null; fun s(t: T): T { l = t; return t }; fun g(): T = l!! }
fun <T : Any> b(f: B<T>.() -> Unit) = B<T>().apply(f)
fun probe() = b { "".let { s(1) }; s(2) }.g().toString()

// FILE: main.kt
fun check(name: String, is_: String, wanted: String) { if (is_ != wanted) throw AssertionError("$name: $is_ instead of $wanted") }

fun box(): String {
    check("p0", "" + p0.probe(), "[1, 1, 2, 2]")
    check("p1", "" + p1.probe(), "[a, 6]")
    check("p2", "" + p2.probe(), "[1, 5]")
    check("p3", "" + p3.probe(), "[1, 2, 1, 2]")
    check("p4", "" + p4.probe(), "[1, 2, 2]")
    check("p5", "" + p5.probe(), "[5, 10, 1, 2]")
    check("p6", "" + p6.probe(), "[null, null, 3.0]")
    check("p7", "" + p7.probe(), "4")
    check("p8", "" + p8.probe(), "1")
    check("p9", "" + p9.probe(), "[1, 2, 2]")
    check("p10", "" + p10.probe(), "{b=1, c=2}")
    check("p11", "" + p11.probe(), "{b=1, q=1}")
    check("p12", "" + p12.probe(), "{b=1, q=1}")
    check("p13", "" + p13.probe(), "{q=1}")
    check("p14", "" + p14.probe(), "{a=1}")
    check("p15", "" + p15.probe(), "{a=1}")
    check("p16", "" + p16.probe(), "{a=1}")
    check("p17", "" + p17.probe(), "[]")
    check("p18", "" + p18.probe(), "[]")
    check("p19", "" + p19.probe(), "[]")
    check("p20", "" + p20.probe(), "[]")
    check("p21", "" + p21.probe(), "{b=1, c=null}")
    check("p22", "" + p22.probe(), "{b=1}")
    check("p23", "" + p23.probe(), "{b=1}")
    check("p24", "" + p24.probe(), "{b=1}")
    check("p25", "" + p25.probe(), "{b=1}")
    check("p26", "" + p26.probe(), "{b=1, c=2}")
    check("p27", "" + p27.probe(), "{a=1}")
    check("p28", "" + p28.probe(), "{a=1}")
    check("p29", "" + p29.probe(), "2")
    check("p30", "" + p30.probe(), "2")
    return "OK"
}
