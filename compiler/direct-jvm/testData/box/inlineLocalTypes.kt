// WITH_STDLIB
// FILE: p0.kt
package p0

@PublishedApi internal inline fun f(g: () -> Int): Int = g() + listOf(object { val v = 1 }).size
fun probe() = "" + f { 1 }

// FILE: p1.kt
package p1

@PublishedApi internal inline fun f(g: () -> Int): Int = g() + listOf(object { val v = 1 }).first().v
fun probe() = "" + f { 1 }

// FILE: p2.kt
package p2

@PublishedApi internal inline fun f(g: () -> Int): Int = g() + (object { val v = 1 } to 2).first.v
fun probe() = "" + f { 1 }

// FILE: p3.kt
package p3

@PublishedApi internal inline fun f(g: () -> Int): Int = g() + mutableListOf(object { val v = 1 }).apply { clear() }.count()
fun probe() = "" + f { 1 }

// FILE: p4.kt
package p4

@PublishedApi internal inline fun f(g: () -> Int): Int = g() + with(object { val v = 1; val w get() = v }) { w }
fun probe() = "" + f { 1 }

// FILE: p5.kt
package p5

@PublishedApi internal inline fun f(g: () -> Int): Int = g() + { val o = object { val v = 1 }; val h = { o.v }; h() }()
fun probe() = "" + f { 1 }

// FILE: p6.kt
package p6

@PublishedApi internal inline fun f(g: () -> Int): Int = g() + sequenceOf(object { val v = 1 }).sumOf { 2 }
fun probe() = "" + f { 1 }

// FILE: p7.kt
package p7

internal inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.run { this.v }
fun probe() = "" + f { 1 }

// FILE: p8.kt
package p8

internal inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.let { 3 }
fun probe() = "" + f { 1 }

// FILE: p9.kt
package p9

internal inline fun f(g: () -> Int): Int = g() + object : Runnable { override fun run() {} }.let<Runnable, Int> { it.run(); 4 }
fun probe() = "" + f { 1 }

// FILE: p10.kt
package p10

internal inline fun f(g: () -> Int): Int = g() + object { val v = 1; fun g() = listOf(1).map { it + v } }.g().size
fun probe() = "" + f { 1 }

// FILE: p11.kt
package p11

internal inline fun f(g: () -> Int): Int = g() + listOf(object { val v = 1 }).fold(0) { a, b -> a + 1 }
fun probe() = "" + f { 1 }

// FILE: p12.kt
package p12

internal inline fun f(g: () -> Int): Int = g() + with(object { val v = 1; val w get() = v }) { w }
fun probe() = "" + f { 1 }

// FILE: p13.kt
package p13

internal inline fun f(g: () -> Int): Int = g() + { val o = object { val v = 1 }; val h = { o.v }; h() }()
fun probe() = "" + f { 1 }

// FILE: p14.kt
package p14

private class B { inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.let { it.v } }
internal class C { inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.v }
fun probe() = "" + B().f { 2 } + C().f { 3 }

// FILE: p15.kt
package p15

private inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.let { it.v }
fun probe() = "" + f { 1 }

// FILE: p16.kt
package p16

private inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.run { v }
fun probe() = "" + f { 1 }

// FILE: p17.kt
package p17

private inline fun f(g: () -> Int): Int = g() + listOf(object { val v = 1 }).map { it.v }.size
fun probe() = "" + f { 1 }

// FILE: p18.kt
package p18

private inline fun f(g: () -> Int): Int = g() + { val x = object { val v = 1 }; x.v }()
fun probe() = "" + f { 1 }

// FILE: p19.kt
package p19

private inline fun f(g: () -> Int): Int = g() + listOf(object { operator fun component1() = 1 }).map { (a) -> a }.size
fun probe() = "" + f { 1 }

// FILE: p20.kt
package p20

private inline fun f(g: () -> Int): Int = g() + object : Runnable { override fun run() {} }.let { 3 }
fun probe() = "" + f { 1 }

// FILE: p21.kt
package p21

private inline fun f(g: () -> Int): Int = g() + object : Runnable { override fun run() {} }.let<Runnable, Int> { it.run(); 4 }
fun probe() = "" + f { 1 }

// FILE: p22.kt
package p22

private inline fun f(g: () -> Int): Int = g() + object { val v = 1; fun g() = listOf(1).map { it + v } }.g().size
fun probe() = "" + f { 1 }

// FILE: p23.kt
package p23

private inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.let { val y = it; 3 }
fun probe() = "" + f { 1 }

// FILE: p24.kt
package p24

private inline fun f(g: () -> Int): Int = g() + listOf(object { val v = 1 }).fold(0) { a, b -> a + 1 }
fun probe() = "" + f { 1 }

// FILE: p25.kt
package p25

private inline fun f(g: () -> Int): Int = g() + object { val v = 1; val w = object { val z = 2 } .let { it.z } }.w
fun probe() = "" + f { 1 }

// FILE: p26.kt
package p26

private inline fun f(g: () -> Int): Int = g() + listOf(object { val v = 1 })[0].v
fun probe() = "" + f { 1 }

// FILE: p27.kt
package p27

private inline fun f(g: () -> Int): Int = g() + (object { val v = 1 } to 2).second
fun probe() = "" + f { 1 }

// FILE: p28.kt
package p28

private inline fun f(g: () -> Int): Int = g() + { val (a, b) = object { val v = 1 } to 2; b }()
fun probe() = "" + f { 1 }

// FILE: p29.kt
package p29

private inline fun f(g: () -> Int): Int = g() + with(listOf(object { val v = 1 })) { size }
fun probe() = "" + f { 1 }

// FILE: p30.kt
package p30

private inline fun f(g: () -> Int): Int = g() + { val h = { x: Any -> 1 }; h(object { }) }()
fun probe() = "" + f { 1 }

// FILE: p31.kt
package p31

private inline fun f(g: () -> Int): Int = g() + { val h = { object { val v = 1 } }; h().v }()
fun probe() = "" + f { 1 }

// FILE: p32.kt
package p32

private inline fun f(g: () -> Int): Int = g() + { val m = object { val v = 1 }::v; m.get() }()
fun probe() = "" + f { 1 }

// FILE: p33.kt
package p33

public inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.let { it.v }
fun probe() = "" + f { 1 }

// FILE: p34.kt
package p34

public inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.run { v }
fun probe() = "" + f { 1 }

// FILE: p35.kt
package p35

public inline fun f(g: () -> Int): Int = g() + listOf(object { val v = 1 }).map { it.v }.size
fun probe() = "" + f { 1 }

// FILE: p36.kt
package p36

public inline fun f(g: () -> Int): Int = g() + { val x = object { val v = 1 }; x.v }()
fun probe() = "" + f { 1 }

// FILE: p37.kt
package p37

public inline fun f(g: () -> Int): Int = g() + listOf(object { operator fun component1() = 1 }).map { (a) -> a }.size
fun probe() = "" + f { 1 }

// FILE: p38.kt
package p38

public inline fun f(g: () -> Int): Int = g() + object : Runnable { override fun run() {} }.let { 3 }
fun probe() = "" + f { 1 }

// FILE: p39.kt
package p39

public inline fun f(g: () -> Int): Int = g() + object : Runnable { override fun run() {} }.let<Runnable, Int> { it.run(); 4 }
fun probe() = "" + f { 1 }

// FILE: p40.kt
package p40

public inline fun f(g: () -> Int): Int = g() + object { val v = 1; fun g() = listOf(1).map { it + v } }.g().size
fun probe() = "" + f { 1 }

// FILE: p41.kt
package p41

public inline fun f(g: () -> Int): Int = g() + object { val v = 1 }.let { val y = it; 3 }
fun probe() = "" + f { 1 }

// FILE: p42.kt
package p42

public inline fun f(g: () -> Int): Int = g() + listOf(object { val v = 1 }).fold(0) { a, b -> a + 1 }
fun probe() = "" + f { 1 }

// FILE: p43.kt
package p43

public inline fun f(g: () -> Int): Int = g() + object { val v = 1; val w = object { val z = 2 } .let { it.z } }.w
fun probe() = "" + f { 1 }

// FILE: p44.kt
package p44

public inline fun f(g: () -> Int): Int = g() + listOf(object { val v = 1 })[0].v
fun probe() = "" + f { 1 }

// FILE: p45.kt
package p45

public inline fun f(g: () -> Int): Int = g() + (object { val v = 1 } to 2).second
fun probe() = "" + f { 1 }

// FILE: p46.kt
package p46

public inline fun f(g: () -> Int): Int = g() + { val (a, b) = object { val v = 1 } to 2; b }()
fun probe() = "" + f { 1 }

// FILE: p47.kt
package p47

public inline fun f(g: () -> Int): Int = g() + with(listOf(object { val v = 1 })) { size }
fun probe() = "" + f { 1 }

// FILE: p48.kt
package p48

public inline fun f(g: () -> Int): Int = g() + { val h = { x: Any -> 1 }; h(object { }) }()
fun probe() = "" + f { 1 }

// FILE: p49.kt
package p49

public inline fun f(g: () -> Int): Int = g() + { val s = java.util.concurrent.atomic.AtomicReference(object { val v = 1 }); s.get().v }()
fun probe() = "" + f { 1 }

// FILE: main.kt
fun check(name: String, is_: String, wanted: String) { if (is_ != wanted) throw AssertionError("$name: $is_ instead of $wanted") }

fun box(): String {
    check("p0", "" + p0.probe(), "2")
    check("p1", "" + p1.probe(), "2")
    check("p2", "" + p2.probe(), "2")
    check("p3", "" + p3.probe(), "1")
    check("p4", "" + p4.probe(), "2")
    check("p5", "" + p5.probe(), "2")
    check("p6", "" + p6.probe(), "3")
    check("p7", "" + p7.probe(), "2")
    check("p8", "" + p8.probe(), "4")
    check("p9", "" + p9.probe(), "5")
    check("p10", "" + p10.probe(), "2")
    check("p11", "" + p11.probe(), "2")
    check("p12", "" + p12.probe(), "2")
    check("p13", "" + p13.probe(), "2")
    check("p14", "" + p14.probe(), "34")
    check("p15", "" + p15.probe(), "2")
    check("p16", "" + p16.probe(), "2")
    check("p17", "" + p17.probe(), "2")
    check("p18", "" + p18.probe(), "2")
    check("p19", "" + p19.probe(), "2")
    check("p20", "" + p20.probe(), "4")
    check("p21", "" + p21.probe(), "5")
    check("p22", "" + p22.probe(), "2")
    check("p23", "" + p23.probe(), "4")
    check("p24", "" + p24.probe(), "2")
    check("p25", "" + p25.probe(), "3")
    check("p26", "" + p26.probe(), "2")
    check("p27", "" + p27.probe(), "3")
    check("p28", "" + p28.probe(), "3")
    check("p29", "" + p29.probe(), "2")
    check("p30", "" + p30.probe(), "2")
    check("p31", "" + p31.probe(), "2")
    check("p32", "" + p32.probe(), "2")
    check("p33", "" + p33.probe(), "2")
    check("p34", "" + p34.probe(), "2")
    check("p35", "" + p35.probe(), "2")
    check("p36", "" + p36.probe(), "2")
    check("p37", "" + p37.probe(), "2")
    check("p38", "" + p38.probe(), "4")
    check("p39", "" + p39.probe(), "5")
    check("p40", "" + p40.probe(), "2")
    check("p41", "" + p41.probe(), "4")
    check("p42", "" + p42.probe(), "2")
    check("p43", "" + p43.probe(), "3")
    check("p44", "" + p44.probe(), "2")
    check("p45", "" + p45.probe(), "3")
    check("p46", "" + p46.probe(), "3")
    check("p47", "" + p47.probe(), "2")
    check("p48", "" + p48.probe(), "2")
    check("p49", "" + p49.probe(), "2")
    return "OK"
}
