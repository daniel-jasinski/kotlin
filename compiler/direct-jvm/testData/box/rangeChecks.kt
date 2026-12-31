// WITH_STDLIB
// FILE: p0.kt
package p0

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = n in 1..5.also { x = it }
  return "$r $log $n $m $x $q" }

// FILE: p1.kt
package p1

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = n in l("a", 1)..l("h", 5)
  return "$r $log $n $m $x $q" }

// FILE: p2.kt
package p2

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { C(0) in C(1)..C(2) }
  return r.toString() }

// FILE: p3.kt
package p3

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val c = C(3); val a = C(1); val b = C(2); c in a..b }
  return r.toString() }

// FILE: p4.kt
package p4

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 3; if (n in 1..l("h", 5)) 1 else 2 }
  return r.toString() }

// FILE: p5.kt
package p5

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 3; !(n in 4..l("h", 5)) && n in 3..l("i", 5) }
  return r.toString() }

// FILE: p6.kt
package p6

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0; run { n in 1..(if (n == 0) return@t "out" else 5) } }
  return r.toString() }

// FILE: p7.kt
package p7

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 3; (n in 1..(try { throw Exception() } catch (e: Exception) { 4 })) == true }
  return r.toString() }

// FILE: p8.kt
package p8

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = when (n) { in 5 downTo run { x = 1; 6 } -> 1; else -> 2 }
  return "$r $log $n $m $x $q" }

// FILE: p9.kt
package p9

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { l("n", 3) in l("a", 5) downTo l("b", 1) }
  return r.toString() }

// FILE: p10.kt
package p10

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = n in 5 downTo m++
  return "$r $log $n $m $x $q" }

// FILE: p11.kt
package p11

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0.5; n in 1.0..l("h", 5.0) }
  return r.toString() }

// FILE: p12.kt
package p12

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = Double.NaN; n !in 1.0..2.0 }
  return r.toString() }

// FILE: p13.kt
package p13

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 1.5f; n in 1.0..l("h", 5.0) }
  return r.toString() }

// FILE: p14.kt
package p14

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0.5; n in 1.0..<l("h", 5.0) }
  return r.toString() }

// FILE: p15.kt
package p15

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = n in 1..(if (l("q", 1) == 0) 5 else 6)
  return "$r $log $n $m $x $q" }

// FILE: p16.kt
package p16

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = when (n) { in 1..++m -> 1; else -> 2 }
  return "$r $log $n $m $x $q" }

// FILE: p17.kt
package p17

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0; n in l("a", listOf(1)).indices }
  return r.toString() }

// FILE: p18.kt
package p18

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 2; n in l("a", "abc").indices }
  return r.toString() }

// FILE: p19.kt
package p19

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val s: List<Int>? = null; val n = -1; n in s!!.indices }
  return r.toString() }

// FILE: p20.kt
package p20

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = -1; n in l("a", hashSetOf(1)).indices }
  return r.toString() }

// FILE: p21.kt
package p21

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = n in il("a", 1)..il("h", 5)
  return "$r $log $n $m $x $q" }

// FILE: p22.kt
package p22

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val s = System.getProperty("java.vendor"); s in "zz"..l("h", "zzz") }
  return r.toString() }

// FILE: p23.kt
package p23

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val x = 0; x in 1..Integer.valueOf(9) }
  return r.toString() }

// FILE: p24.kt
package p24

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = java.math.BigDecimal(1); val m = java.math.BigDecimal(2); n in m..l("h", java.math.BigDecimal(3)) }
  return r.toString() }

// FILE: p25.kt
package p25

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = q in 1..run { x = 1; 5 }
  return "$r $log $n $m $x $q" }

// FILE: p26.kt
package p26

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = n in run { x = 1; 5 }..9
  return "$r $log $n $m $x $q" }

// FILE: p27.kt
package p27

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = when (n) { in 1..q++ -> 1; else -> 2 }
  return "$r $log $n $m $x $q" }

// FILE: p28.kt
package p28

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { var i = 5; i in l("a", 4)..run { i = 9; 6 } }
  return r.toString() }

// FILE: p29.kt
package p29

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { var m = 0; l("x", 3) in m..run { m = 7; 8 } }
  return r.toString() }

// FILE: p30.kt
package p30

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { var m = 9; m in l("q", 10)..<run { m = 2; 5 } }
  return r.toString() }

// FILE: p31.kt
package p31

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n: Short = 0; n in 1..l("h", 5) }
  return r.toString() }

// FILE: p32.kt
package p32

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 6; n in 1..l("h", 5L) }
  return r.toString() }

// FILE: p33.kt
package p33

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 5; n in 1 until l("h", 5) }
  return r.toString() }

// FILE: p34.kt
package p34

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 'c'; n in 'a'..l("h", 'd') }
  return r.toString() }

// FILE: p35.kt
package p35

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { P(0).f() }
  return r.toString() }

// FILE: p36.kt
package p36

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0; n in K..l("h", 5) }
  return r.toString() }

// FILE: p37.kt
package p37

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { (1 + 1) in 3..l("h", 5) }
  return r.toString() }

// FILE: p38.kt
package p38

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0; n in "a".length..l("h", 5) }
  return r.toString() }

// FILE: p39.kt
package p39

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0; n in 'a'.code..l("h", 5) }
  return r.toString() }

// FILE: p40.kt
package p40

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0; val m by lazy { l("z", 1) }; n in m..l("h", 5) }
  return r.toString() }

// FILE: p41.kt
package p41

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0; (1..l("h", 5)).contains(n) }
  return r.toString() }

// FILE: p42.kt
package p42

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = n in 1..run { x = 1; 5 }
  return "$r $log $n $m $x $q" }

// FILE: p43.kt
package p43

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = n in 1..(m++ + 1)
  return "$r $log $n $m $x $q" }

// FILE: p44.kt
package p44

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val x: Int? = 0; x in 1..l("h", 5) }
  return r.toString() }

// FILE: p45.kt
package p45

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { when (val x: Any = 0) { !is Int -> 1; in 1..l("h", 5) -> 2; else -> 3 } }
  return r.toString() }

// FILE: p46.kt
package p46

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val x: Comparable<String> = "a"; if (x is String) x in "b"..l("h", "c") else 9 }
  return r.toString() }

// FILE: p47.kt
package p47

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = n++ in 1..m++
  return "$r $log $n $m $x $q" }

// FILE: p48.kt
package p48

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = when (n) { in 1..(1 + run { x = 1; 5 }) -> 1; else -> 2 }
  return "$r $log $n $m $x $q" }

// FILE: p49.kt
package p49

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(b()); r.add(log) }
  t { val n: UByte = 0u; val m: UByte = 5u; n in m..m }
  return r.toString() }

// FILE: p50.kt
package p50

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(b()); r.add(log) }
  t { val n: UByte = 200u; val a: UByte = 100u; val b: UByte = 255u; n in a..l("h", b) }
  return r.toString() }

// FILE: p51.kt
package p51

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(b()); r.add(log) }
  t { val n: UByte = 0u; n in 1uL..l("h", 5uL) }
  return r.toString() }

// FILE: p52.kt
package p52

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(b()); r.add(log) }
  t { val n: UShort = 7u; val m: UInt = 5u; m in n..l("h", n) }
  return r.toString() }

// FILE: p53.kt
package p53

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0u; n in 1u..l("h", 5u) }
  return r.toString() }

// FILE: p54.kt
package p54

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0uL; n in 1uL..l("h", 5uL) }
  return r.toString() }

// FILE: p55.kt
package p55

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { l("n", 3u) in l("g", 1u)..l("h", 5u) }
  return r.toString() }

// FILE: p56.kt
package p56

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
class C(val i: Int) : Comparable<C> { override fun compareTo(other: C): Int { log += "<$i,${other.i}>"; return i - other.i } override fun toString() = "C$i" }
object O : Comparable<O> { override fun compareTo(other: O): Int { log += "o"; return 0 } }
class P(var p: Int) { val q = 3; fun f(): Boolean = p in 1..l("h", 5); fun g(n: Int) = n in p..l("h", 5); fun t(n: Int) = n in q..l("h", 5) }
const val K = 1
enum class E { A, B, D }
fun probe(): String { val r = ArrayList<Any?>(); fun t(b: () -> Any?) { log = ""; r.add(try { b() } catch (e: Exception) { e.javaClass.simpleName }); r.add(log) }
  t { val n = 0uL; n in 1u..5u }
  return r.toString() }

// FILE: p57.kt
package p57

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = when (n) { in 1 until m++ -> 1; else -> 2 }
  return "$r $log $n $m $x $q" }

// FILE: p58.kt
package p58

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
inline fun <T> il(s: String, t: T): T { log += s; return t }
fun probe(): String { var n = 0; var m = 0; var x = 0; var q = 0L; val c = 'a'; val d = 0.5
  val r = when (n) { in 1..when { m++ == 0 -> 5; else -> 6 } -> 1; else -> 2 }
  return "$r $log $n $m $x $q" }

// FILE: p59.kt
package p59

fun <T: X, X: UInt> t(arg: T): Int where X : Comparable<UInt> { var s = 0; for (i in arg..arg+3U) s += i.toInt(); return s }
fun probe() = "" + t(3U) + t(0U)

// FILE: main.kt
fun check(name: String, is_: String, wanted: String) { if (is_ != wanted) throw AssertionError("$name: $is_ instead of $wanted") }

fun box(): String {
    check("p0", "" + p0.probe(), "false  0 0 0 0")
    check("p1", "" + p1.probe(), "false ah 0 0 0 0")
    check("p2", "" + p2.probe(), "[false, <0,1>]")
    check("p3", "" + p3.probe(), "[false, <3,1><3,2>]")
    check("p4", "" + p4.probe(), "[1, h]")
    check("p5", "" + p5.probe(), "[true, i]")
    check("p6", "" + p6.probe(), "[false, ]")
    check("p7", "" + p7.probe(), "[true, ]")
    check("p8", "" + p8.probe(), "2  0 0 1 0")
    check("p9", "" + p9.probe(), "[true, abn]")
    check("p10", "" + p10.probe(), "true  0 1 0 0")
    check("p11", "" + p11.probe(), "[false, ]")
    check("p12", "" + p12.probe(), "[true, ]")
    check("p13", "" + p13.probe(), "[true, h]")
    check("p14", "" + p14.probe(), "[false, h]")
    check("p15", "" + p15.probe(), "false  0 0 0 0")
    check("p16", "" + p16.probe(), "2  0 0 0 0")
    check("p17", "" + p17.probe(), "[true, a]")
    check("p18", "" + p18.probe(), "[true, a]")
    check("p19", "" + p19.probe(), "[false, ]")
    check("p20", "" + p20.probe(), "[false, ]")
    check("p21", "" + p21.probe(), "false ah 0 0 0 0")
    check("p22", "" + p22.probe(), "[false, h]")
    check("p23", "" + p23.probe(), "[false, ]")
    check("p24", "" + p24.probe(), "[false, ]")
    check("p25", "" + p25.probe(), "false  0 0 0 0")
    check("p26", "" + p26.probe(), "false  0 0 1 0")
    check("p27", "" + p27.probe(), "2  0 0 0 1")
    check("p28", "" + p28.probe(), "[true, a]")
    check("p29", "" + p29.probe(), "[false, x]")
    check("p30", "" + p30.probe(), "[false, q]")
    check("p31", "" + p31.probe(), "[false, h]")
    check("p32", "" + p32.probe(), "[false, h]")
    check("p33", "" + p33.probe(), "[false, h]")
    check("p34", "" + p34.probe(), "[true, h]")
    check("p35", "" + p35.probe(), "[false, h]")
    check("p36", "" + p36.probe(), "[false, ]")
    check("p37", "" + p37.probe(), "[false, ]")
    check("p38", "" + p38.probe(), "[false, h]")
    check("p39", "" + p39.probe(), "[false, h]")
    check("p40", "" + p40.probe(), "[false, zh]")
    check("p41", "" + p41.probe(), "[false, h]")
    check("p42", "" + p42.probe(), "false  0 0 0 0")
    check("p43", "" + p43.probe(), "false  0 0 0 0")
    check("p44", "" + p44.probe(), "[false, h]")
    check("p45", "" + p45.probe(), "[3, h]")
    check("p46", "" + p46.probe(), "[false, h]")
    check("p47", "" + p47.probe(), "false  1 1 0 0")
    check("p48", "" + p48.probe(), "2  0 0 0 0")
    check("p49", "" + p49.probe(), "[false, ]")
    check("p50", "" + p50.probe(), "[true, h]")
    check("p51", "" + p51.probe(), "[false, h]")
    check("p52", "" + p52.probe(), "[false, ]")
    check("p53", "" + p53.probe(), "[false, ]")
    check("p54", "" + p54.probe(), "[false, ]")
    check("p55", "" + p55.probe(), "[true, ghn]")
    check("p56", "" + p56.probe(), "[false, ]")
    check("p57", "" + p57.probe(), "2  0 0 0 0")
    check("p58", "" + p58.probe(), "2  0 0 0 0")
    check("p59", "" + p59.probe(), "186")
    return "OK"
}
