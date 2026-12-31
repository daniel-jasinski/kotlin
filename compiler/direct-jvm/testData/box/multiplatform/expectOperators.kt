// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class V(x: Int) { operator fun plus(o: V): V; operator fun compareTo(o: V): Int; operator fun get(i: Int): Int; operator fun component1(): Int; operator fun invoke(): Int; infix fun to2(o: V): Int; operator fun iterator(): Iterator<Int>; operator fun contains(i: Int): Boolean }
fun f(): String { val a = V(1); val b = V(2); val c = a + b; val (d) = c; var e = 0; for (i in c) e += i; return "${a < b}${c[0]}$d${c()}${a to2 b}$e${3 in c}" }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class V actual constructor(val x: Int) { actual operator fun plus(o: V) = V(x + o.x); actual operator fun compareTo(o: V) = x.compareTo(o.x); actual operator fun get(i: Int) = x + i; actual operator fun component1() = x; actual operator fun invoke() = x * 2; actual infix fun to2(o: V) = x - o.x; actual operator fun iterator() = listOf(x, x).iterator(); actual operator fun contains(i: Int) = i == x }
fun result(): String = f()

fun box(): String = result().let { if (it == "true336-16true") "OK" else it }
