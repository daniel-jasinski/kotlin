// WITH_STDLIB
// FILE: p0.kt
package p0

fun <E> pick(a: E, b: E): E = a
fun probe(): String { val c = true; val k = listOf<Any>(5, 6u); return "" + k + (k as Any).javaClass }

// FILE: p1.kt
package p1

fun <E> pick(a: E, b: E): E = a
fun probe(): String { val c = true; val k = pick(5, 6u.toUInt()); return "" + k + (k as Any).javaClass }

// FILE: p2.kt
package p2

fun <E> pick(a: E, b: E): E = a
fun probe(): String { val c = true; val k = pick(5, 6uL); return "" + k + (k as Any).javaClass }

// FILE: p3.kt
package p3

fun <E> pick(a: E, b: E): E = a
fun probe(): String { val c = true; val k = listOf(5, 6L); return "" + k + (k as Any).javaClass }

// FILE: p4.kt
package p4

fun <E> pick(a: E, b: E): E = a
fun probe(): String { val c = true; val k = pick<Any>(5, 6u); return "" + k + (k as Any).javaClass }

// FILE: p5.kt
package p5

fun <E> pick(a: E, b: E): E = a
fun probe(): String { val c = true; val k = listOf(5, 6u, ""); return "" + k + (k as Any).javaClass }

// FILE: p6.kt
package p6

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(run { 5 }, 6L)); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p7.kt
package p7

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(idt(5), 6L)); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p8.kt
package p8

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(maxOf(6L, run { 5 })); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p9.kt
package p9

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(idt(5), 3000000000)); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p10.kt
package p10

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(mapOf(1 to 5, 2 to idt(6L))); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p11.kt
package p11

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L, 1.let { 5 })); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p12.kt
package p12

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(setOf(5L, idt(5))); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p13.kt
package p13

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(1, 2).map { if (it == 1) 5 else 6L }); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p14.kt
package p14

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(listOf(idt(5)), listOf(5L))); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p15.kt
package p15

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L, null, idt(5))); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p16.kt
package p16

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(1.5, idt(5))); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p17.kt
package p17

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6.toShort(), idt(5))); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p18.kt
package p18

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6.toByte(), idt(500))); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p19.kt
package p19

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(*(buildList { add(idt(5)); add(5L) }).toTypedArray<Any?>()); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p20.kt
package p20

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L, idt<Int>(5))); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p21.kt
package p21

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L, idt(5 + 1))); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p22.kt
package p22

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L, idt(-5))); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p23.kt
package p23

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(arrayOf(6L, idt(5)).toList()); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p24.kt
package p24

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L, with(listOf(1)) { return@with 5 })); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p25.kt
package p25

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L, *arrayOf(5))); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p26.kt
package p26

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L, idt(5)!!)); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p27.kt
package p27

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(idt(5), 6L as Long?)); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p28.kt
package p28

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(sequenceOf(6L, idt(5)).toList()); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p29.kt
package p29

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L).ifEmpty { listOf(5) }); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p30.kt
package p30

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L).firstOrNull() ?: 5); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p31.kt
package p31

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L).firstOrNull() ?: idt(5)); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p32.kt
package p32

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L).getOrElse(3) { 5 }); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p33.kt
package p33

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L).getOrElse(3) { idt(5) }); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p34.kt
package p34

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L).fold(0) { a, b -> a + 1 }); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p35.kt
package p35

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(listOf(6L, listOf(1).size)); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p36.kt
package p36

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(mapOf(1 to 6L).getOrDefault(2, 5)); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p37.kt
package p37

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any?>(mapOf(1 to 6L).getOrElse(2) { 5 }); return "" + k + ((k[0] as? List<Any?>) ?: k).map { it?.javaClass } }

// FILE: p38.kt
package p38

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { add(run { 5 }) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p39.kt
package p39

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { add(idt(5)) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p40.kt
package p40

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { add(idt(5)); add(idt(6)) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p41.kt
package p41

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { add(5); add(idt(6)) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p42.kt
package p42

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { add(run { 5 }); add(6L) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p43.kt
package p43

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { add(run { 5 }); add(1.5) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p44.kt
package p44

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { add(run { 5 }); add(null) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p45.kt
package p45

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildMap { put(1, run { 5 }); put(2, idt(7)) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p46.kt
package p46

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { val x = idt(5); add(x) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p47.kt
package p47

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { addAll(listOf(idt(5))) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p48.kt
package p48

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { addAll(listOf(5)); add(6L) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p49.kt
package p49

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { addAll(listOf(idt(5))); add(6L) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p50.kt
package p50

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { add(if (size == 0) idt(5) else idt(6)) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p51.kt
package p51

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildSet { add(run { 5 }); addAll(listOf(6L)) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p52.kt
package p52

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { repeat(2) { add(run { it }) } }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p53.kt
package p53

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { repeat(2) { add(run { 5 }) } }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p54.kt
package p54

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList<Long> { add(run { 5 }) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p55.kt
package p55

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = buildList { add(5.let { it }) }; return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p56.kt
package p56

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(listOf(1L).maxOfOrNull { 5 } ?: 6); return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p57.kt
package p57

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(5.takeIf { false } ?: 6L); return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p58.kt
package p58

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(run<Int?> { 5 } ?: 6L); return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p59.kt
package p59

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(5.let { it } ?: 6L); return "" + k + (if (k is Map<*, *>) k.values.toList() else (k as Iterable<Any?>)).map { it?.javaClass } }

// FILE: p60.kt
package p60

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(listOf(1).sumOf { 5 }, 6L); return "" + k + k.map { it?.javaClass } }

// FILE: p61.kt
package p61

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(listOf(1).flatMap { listOf(5) }, listOf(6L)); return "" + k + k.map { it?.javaClass } }

// FILE: p62.kt
package p62

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(listOf(1).maxOf { it }, 6L); return "" + k + k.map { it?.javaClass } }

// FILE: p63.kt
package p63

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(listOf(1L).maxOf { idt(it) }, 5); return "" + k + k.map { it?.javaClass } }

// FILE: p64.kt
package p64

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(listOf(1L).maxOf { idt(it) }, idt(5)); return "" + k + k.map { it?.javaClass } }

// FILE: p65.kt
package p65

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(listOf(1).maxOf { 5 }); return "" + k + k.map { it?.javaClass } }

// FILE: p66.kt
package p66

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf<Any>(listOf(1).maxOf { 5 }, 6L); return "" + k + k.map { it?.javaClass } }

// FILE: p67.kt
package p67

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(1?.let { idt(6L) }, 5); return "" + k + k.map { it?.javaClass } }

// FILE: p68.kt
package p68

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun probe(): String { val k = listOf(1.let { null ?: 5 }, 6L); return "" + k + k.map { it?.javaClass } }

// FILE: p69.kt
package p69

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { 5 }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p70.kt
package p70

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { idt(5) }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p71.kt
package p71

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { idt(6L) }, 5); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p72.kt
package p72

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { 5 }, 6); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p73.kt
package p73

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.run { 5 }, null); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p74.kt
package p74

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { 5 }, 1.5); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p75.kt
package p75

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { null }, 5L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p76.kt
package p76

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { idt(null) }, 5L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p77.kt
package p77

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { listOf(5) }, listOf(5L)); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p78.kt
package p78

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { 5 }?.let { it }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p79.kt
package p79

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.length?.let { 5 }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p80.kt
package p80

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf<Any?>(m?.let { 5 }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p81.kt
package p81

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf<Long?>(m?.let { 5 }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null).length

// FILE: p82.kt
package p82

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(run { idt(5) }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p83.kt
package p83

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(1.let { idt(5) }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p84.kt
package p84

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(run { if (m == null) idt(5) else idt(7) }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p85.kt
package p85

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(run { val x = 1; idt(5) }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p86.kt
package p86

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(run { run { idt(5) } }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p87.kt
package p87

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(run { m?.let { idt(5) } }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p88.kt
package p88

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(run { listOf(idt(5)) }, listOf(6L)); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p89.kt
package p89

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(run { null ?: idt(5) }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p90.kt
package p90

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(run { return@run idt(5) }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p91.kt
package p91

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.run { m?.let { 5 } }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p92.kt
package p92

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(1).map { idt(5) } + 6L; return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p93.kt
package p93

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(run { (idt(5)) }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p94.kt
package p94

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(run { try { idt(5) } finally { } }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p95.kt
package p95

fun <E> pick(a: E, b: E): E = a
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(with(m) { idt(5) }, 6L); return "" + k + k.map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p96.kt
package p96

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf(f(1)!!, f(2L)!!); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p97.kt
package p97

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf(f(1)!!, 2); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p98.kt
package p98

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf(f(1)!!, 2L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p99.kt
package p99

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf(f(f(1)!!)!!, 2L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p100.kt
package p100

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf(f(1)!!); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p101.kt
package p101

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = maxOf(f(1)!!, 2); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p102.kt
package p102

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = maxOf(f(1)!!, 2L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p103.kt
package p103

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf(m!!.let { f(5) }!!, 6L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p104.kt
package p104

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf<Any>(f(1)!!, 2L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p105.kt
package p105

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf<Long>(f(1)!!, 2L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p106.kt
package p106

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf(f(1)!!, null, 2L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p107.kt
package p107

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf(f(1)!!, 1.5); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p108.kt
package p108

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf(run { f(5)!! }, 6L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p109.kt
package p109

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf(f(1)!!.toLong(), 2); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p110.kt
package p110

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = setOf(f(1)!!.let { it }, 2L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p111.kt
package p111

fun <E> f(a: E): E? = a
fun bx(m: String?): String { val k = listOf((f(1))!!, 2L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a")

// FILE: p112.kt
package p112

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { 1 } ?: 2, 3); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p113.kt
package p113

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { idt(1) } ?: 2, "a"); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p114.kt
package p114

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { idt(1) } ?: 2, 1.5); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p115.kt
package p115

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(listOf(3, 9).top()!! + 1, 3L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p116.kt
package p116

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(listOf(3, 9).top()!!, 3); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p117.kt
package p117

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(listOf(3, 9).top() ?: 3, 3); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p118.kt
package p118

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(listOf(3, 9).firstOrNull(), 3L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p119.kt
package p119

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(listOf(3, 9).maxOrNull() ?: 7, 3); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p120.kt
package p120

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = maxOf(listOf(3, 9).maxOrNull() ?: 7, 3); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p121.kt
package p121

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.length ?: 0, 3); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p122.kt
package p122

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.toIntOrNull() ?: 0, 3L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p123.kt
package p123

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(1.let { it + 1 } ?: 2, 3L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p124.kt
package p124

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf((m?.let { idt(1) } ?: 2) + 1, 3L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p125.kt
package p125

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = mutableListOf(m?.let { idt(1) } ?: 2).also { it.add(4) }; return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p126.kt
package p126

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = buildList { add(m?.let { idt(1) } ?: 2); add(5) }; return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p127.kt
package p127

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf(m?.let { idt(1u) } ?: 2u, 3u); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p128.kt
package p128

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf<Long>(m?.let { 1L } ?: 2, 3); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: p129.kt
package p129

typealias J = java.lang.Long
fun <T> List<T>.top(): T? = lastOrNull()
fun <E> idt(a: E): E = a
fun bx(m: String?): String { val k = listOf<Any?>(m?.let { idt(1) } ?: 2, 3L); return "" + k + ((k as? Iterable<Any?>) ?: listOf(k)).map { (it as Any?)?.javaClass } }
fun probe() = bx("a") + bx(null)

// FILE: main.kt
fun check(name: String, is_: String, wanted: String) { if (is_ != wanted) throw AssertionError("$name: $is_ instead of $wanted") }

fun box(): String {
    check("p0", "" + p0.probe(), "[5, 6]class java.util.Arrays\$ArrayList")
    check("p1", "" + p1.probe(), "5class java.lang.Integer")
    check("p2", "" + p2.probe(), "5class java.lang.Integer")
    check("p3", "" + p3.probe(), "[5, 6]class java.util.Arrays\$ArrayList")
    check("p4", "" + p4.probe(), "5class java.lang.Integer")
    check("p5", "" + p5.probe(), "[5, 6, ]class java.util.Arrays\$ArrayList")
    check("p6", "" + p6.probe(), "[[5, 6]][class java.lang.Long, class java.lang.Long]")
    check("p7", "" + p7.probe(), "[[5, 6]][class java.lang.Long, class java.lang.Long]")
    check("p8", "" + p8.probe(), "[6][class java.lang.Long]")
    check("p9", "" + p9.probe(), "[[5, 3000000000]][class java.lang.Long, class java.lang.Long]")
    check("p10", "" + p10.probe(), "[{1=5, 2=6}][class java.util.LinkedHashMap]")
    check("p11", "" + p11.probe(), "[[6, 5]][class java.lang.Long, class java.lang.Long]")
    check("p12", "" + p12.probe(), "[[5]][class java.util.LinkedHashSet]")
    check("p13", "" + p13.probe(), "[[5, 6]][class java.lang.Long, class java.lang.Long]")
    check("p14", "" + p14.probe(), "[[[5], [5]]][class java.util.Collections\$SingletonList, class java.util.Collections\$SingletonList]")
    check("p15", "" + p15.probe(), "[[6, null, 5]][class java.lang.Long, null, class java.lang.Long]")
    check("p16", "" + p16.probe(), "[[1.5, 5]][class java.lang.Double, class java.lang.Integer]")
    check("p17", "" + p17.probe(), "[[6, 5]][class java.lang.Short, class java.lang.Short]")
    check("p18", "" + p18.probe(), "[[6, 500]][class java.lang.Byte, class java.lang.Integer]")
    check("p19", "" + p19.probe(), "[5, 5][class java.lang.Long, class java.lang.Long]")
    check("p20", "" + p20.probe(), "[[6, 5]][class java.lang.Long, class java.lang.Integer]")
    check("p21", "" + p21.probe(), "[[6, 6]][class java.lang.Long, class java.lang.Long]")
    check("p22", "" + p22.probe(), "[[6, -5]][class java.lang.Long, class java.lang.Long]")
    check("p23", "" + p23.probe(), "[[6, 5]][class java.lang.Long, class java.lang.Long]")
    check("p24", "" + p24.probe(), "[[6, 5]][class java.lang.Long, class java.lang.Long]")
    check("p25", "" + p25.probe(), "[[6, 5]][class java.lang.Long, class java.lang.Integer]")
    check("p26", "" + p26.probe(), "[[6, 5]][class java.lang.Long, class java.lang.Long]")
    check("p27", "" + p27.probe(), "[[5, 6]][class java.lang.Long, class java.lang.Long]")
    check("p28", "" + p28.probe(), "[[6, 5]][class java.lang.Long, class java.lang.Long]")
    check("p29", "" + p29.probe(), "[[6]][class java.lang.Long]")
    check("p30", "" + p30.probe(), "[6][class java.lang.Long]")
    check("p31", "" + p31.probe(), "[6][class java.lang.Long]")
    check("p32", "" + p32.probe(), "[5][class java.lang.Long]")
    check("p33", "" + p33.probe(), "[5][class java.lang.Long]")
    check("p34", "" + p34.probe(), "[1][class java.lang.Integer]")
    check("p35", "" + p35.probe(), "[[6, 1]][class java.lang.Long, class java.lang.Integer]")
    check("p36", "" + p36.probe(), "[5][class java.lang.Long]")
    check("p37", "" + p37.probe(), "[5][class java.lang.Long]")
    check("p38", "" + p38.probe(), "[5][class java.lang.Integer]")
    check("p39", "" + p39.probe(), "[5][class java.lang.Integer]")
    check("p40", "" + p40.probe(), "[5, 6][class java.lang.Integer, class java.lang.Integer]")
    check("p41", "" + p41.probe(), "[5, 6][class java.lang.Integer, class java.lang.Integer]")
    check("p42", "" + p42.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p43", "" + p43.probe(), "[5, 1.5][class java.lang.Integer, class java.lang.Double]")
    check("p44", "" + p44.probe(), "[5, null][class java.lang.Integer, null]")
    check("p45", "" + p45.probe(), "{1=5, 2=7}[class java.lang.Integer, class java.lang.Integer]")
    check("p46", "" + p46.probe(), "[5][class java.lang.Integer]")
    check("p47", "" + p47.probe(), "[5][class java.lang.Integer]")
    check("p48", "" + p48.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p49", "" + p49.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p50", "" + p50.probe(), "[5][class java.lang.Integer]")
    check("p51", "" + p51.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p52", "" + p52.probe(), "[0, 1][class java.lang.Integer, class java.lang.Integer]")
    check("p53", "" + p53.probe(), "[5, 5][class java.lang.Integer, class java.lang.Integer]")
    check("p54", "" + p54.probe(), "[5][class java.lang.Long]")
    check("p55", "" + p55.probe(), "[5][class java.lang.Integer]")
    check("p56", "" + p56.probe(), "[5][class java.lang.Integer]")
    check("p57", "" + p57.probe(), "[6][class java.lang.Long]")
    check("p58", "" + p58.probe(), "[5][class java.lang.Integer]")
    check("p59", "" + p59.probe(), "[5][class java.lang.Integer]")
    check("p60", "" + p60.probe(), "[5, 6][class java.lang.Integer, class java.lang.Long]")
    check("p61", "" + p61.probe(), "[[5], [6]][class java.util.ArrayList, class java.util.Collections\$SingletonList]")
    check("p62", "" + p62.probe(), "[1, 6][class java.lang.Integer, class java.lang.Long]")
    check("p63", "" + p63.probe(), "[1, 5][long, long]")
    check("p64", "" + p64.probe(), "[1, 5][long, long]")
    check("p65", "" + p65.probe(), "[5][int]")
    check("p66", "" + p66.probe(), "[5, 6][class java.lang.Integer, class java.lang.Long]")
    check("p67", "" + p67.probe(), "[6, 5][class java.lang.Long, class java.lang.Long]")
    check("p68", "" + p68.probe(), "[5, 6][long, long]")
    check("p69", "" + p69.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]37")
    check("p70", "" + p70.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]37")
    check("p71", "" + p71.probe(), "[6, 5][class java.lang.Long, class java.lang.Long]37")
    check("p72", "" + p72.probe(), "[5, 6][class java.lang.Integer, class java.lang.Integer]40")
    check("p73", "" + p73.probe(), "[5, null][class java.lang.Integer, null]24")
    check("p74", "" + p74.probe(), "[5, 1.5][class java.lang.Integer, class java.lang.Double]41")
    check("p75", "" + p75.probe(), "[null, 5][null, class java.lang.Long]37")
    check("p76", "" + p76.probe(), "[null, 5][null, class java.lang.Long]37")
    check("p77", "" + p77.probe(), "[[5], [5]][class java.util.Collections\$SingletonList, class java.util.Collections\$SingletonList]60")
    check("p78", "" + p78.probe(), "[5, 6][class java.lang.Integer, class java.lang.Long]37")
    check("p79", "" + p79.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]37")
    check("p80", "" + p80.probe(), "[5, 6][class java.lang.Integer, class java.lang.Long]37")
    check("p81", "" + p81.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]37")
    check("p82", "" + p82.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p83", "" + p83.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p84", "" + p84.probe(), "[7, 6][class java.lang.Long, class java.lang.Long]")
    check("p85", "" + p85.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p86", "" + p86.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p87", "" + p87.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p88", "" + p88.probe(), "[[5], [6]][class java.util.Collections\$SingletonList, class java.util.Collections\$SingletonList]")
    check("p89", "" + p89.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p90", "" + p90.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p91", "" + p91.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p92", "" + p92.probe(), "[5, 6][class java.lang.Integer, class java.lang.Long]")
    check("p93", "" + p93.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p94", "" + p94.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p95", "" + p95.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p96", "" + p96.probe(), "[1, 2][class java.lang.Long, class java.lang.Long]")
    check("p97", "" + p97.probe(), "[1, 2][class java.lang.Integer, class java.lang.Integer]")
    check("p98", "" + p98.probe(), "[1, 2][class java.lang.Long, class java.lang.Long]")
    check("p99", "" + p99.probe(), "[1, 2][class java.lang.Long, class java.lang.Long]")
    check("p100", "" + p100.probe(), "[1][class java.lang.Integer]")
    check("p101", "" + p101.probe(), "2[class java.lang.Integer]")
    check("p102", "" + p102.probe(), "2[class java.lang.Long]")
    check("p103", "" + p103.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p104", "" + p104.probe(), "[1, 2][class java.lang.Integer, class java.lang.Long]")
    check("p105", "" + p105.probe(), "[1, 2][class java.lang.Long, class java.lang.Long]")
    check("p106", "" + p106.probe(), "[1, null, 2][class java.lang.Long, null, class java.lang.Long]")
    check("p107", "" + p107.probe(), "[1, 1.5][class java.lang.Integer, class java.lang.Double]")
    check("p108", "" + p108.probe(), "[5, 6][class java.lang.Long, class java.lang.Long]")
    check("p109", "" + p109.probe(), "[1, 2][class java.lang.Long, class java.lang.Long]")
    check("p110", "" + p110.probe(), "[1, 2][class java.lang.Integer, class java.lang.Long]")
    check("p111", "" + p111.probe(), "[1, 2][class java.lang.Long, class java.lang.Long]")
    check("p112", "" + p112.probe(), "[1, 3][class java.lang.Integer, class java.lang.Integer][2, 3][class java.lang.Integer, class java.lang.Integer]")
    check("p113", "" + p113.probe(), "[1, a][class java.lang.Integer, class java.lang.String][2, a][class java.lang.Integer, class java.lang.String]")
    check("p114", "" + p114.probe(), "[1, 1.5][class java.lang.Integer, class java.lang.Double][2, 1.5][class java.lang.Integer, class java.lang.Double]")
    check("p115", "" + p115.probe(), "[10, 3][class java.lang.Integer, class java.lang.Long][10, 3][class java.lang.Integer, class java.lang.Long]")
    check("p116", "" + p116.probe(), "[9, 3][class java.lang.Integer, class java.lang.Integer][9, 3][class java.lang.Integer, class java.lang.Integer]")
    check("p117", "" + p117.probe(), "[9, 3][class java.lang.Integer, class java.lang.Integer][9, 3][class java.lang.Integer, class java.lang.Integer]")
    check("p118", "" + p118.probe(), "[3, 3][class java.lang.Integer, class java.lang.Long][3, 3][class java.lang.Integer, class java.lang.Long]")
    check("p119", "" + p119.probe(), "[9, 3][class java.lang.Integer, class java.lang.Integer][9, 3][class java.lang.Integer, class java.lang.Integer]")
    check("p120", "" + p120.probe(), "9[class java.lang.Integer]9[class java.lang.Integer]")
    check("p121", "" + p121.probe(), "[1, 3][class java.lang.Integer, class java.lang.Integer][0, 3][class java.lang.Integer, class java.lang.Integer]")
    check("p122", "" + p122.probe(), "[0, 3][class java.lang.Integer, class java.lang.Long][0, 3][class java.lang.Integer, class java.lang.Long]")
    check("p123", "" + p123.probe(), "[2, 3][class java.lang.Integer, class java.lang.Long][2, 3][class java.lang.Integer, class java.lang.Long]")
    check("p124", "" + p124.probe(), "[2, 3][class java.lang.Integer, class java.lang.Long][3, 3][class java.lang.Integer, class java.lang.Long]")
    check("p125", "" + p125.probe(), "[1, 4][class java.lang.Integer, class java.lang.Integer][2, 4][class java.lang.Integer, class java.lang.Integer]")
    check("p126", "" + p126.probe(), "[1, 5][class java.lang.Integer, class java.lang.Integer][2, 5][class java.lang.Integer, class java.lang.Integer]")
    check("p127", "" + p127.probe(), "[1, 3][class kotlin.UInt, class kotlin.UInt][2, 3][class kotlin.UInt, class kotlin.UInt]")
    check("p128", "" + p128.probe(), "[1, 3][class java.lang.Long, class java.lang.Long][2, 3][class java.lang.Long, class java.lang.Long]")
    check("p129", "" + p129.probe(), "[1, 3][class java.lang.Integer, class java.lang.Long][2, 3][class java.lang.Integer, class java.lang.Long]")
    return "OK"
}
