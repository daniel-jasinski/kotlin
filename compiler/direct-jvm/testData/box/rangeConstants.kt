// WITH_STDLIB
// FILE: p0.kt
package p0

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = 'a'; m in 'b'..l("h", 'z') }
 return "$r $log" }

// FILE: p1.kt
package p1

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = 'a'; m in '\u0062'..l("h", 'z') }
 return "$r $log" }

// FILE: p2.kt
package p2

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = 'a'; m in "b"[0]..l("h", 'z') }
 return "$r $log" }

// FILE: p3.kt
package p3

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = 0.5; m in Math.PI..l("h", 5.0) }
 return "$r $log" }

// FILE: p4.kt
package p4

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = 0.5; m in 0.1 + 0.2..l("h", 5.0) }
 return "$r $log" }

// FILE: p5.kt
package p5

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = 0.5; m in -(-1.0)..l("h", 5.0) }
 return "$r $log" }

// FILE: p6.kt
package p6

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in 1.inv() + 9..l("h", 5) }
 return "$r $log" }

// FILE: p7.kt
package p7

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in 5.toByte().toInt()..l("h", 5) }
 return "$r $log" }

// FILE: p8.kt
package p8

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in S.length..l("h", 5) }
 return "$r $log" }

// FILE: p9.kt
package p9

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in K + 1..l("h", 5) }
 return "$r $log" }

// FILE: p10.kt
package p10

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in Q.J..l("h", 5) }
 return "$r $log" }

// FILE: p11.kt
package p11

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in Integer.MAX_VALUE..l("h", 5) }
 return "$r $log" }

// FILE: p12.kt
package p12

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in (1)..l("h", 5) }
 return "$r $log" }

// FILE: p13.kt
package p13

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in 2 - 1..l("h", 5) }
 return "$r $log" }

// FILE: p14.kt
package p14

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in Byte.MAX_VALUE + 1..l("h", 5) }
 return "$r $log" }

// FILE: p15.kt
package p15

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in 1.mod(5)..l("h", 5) }
 return "$r $log" }

// FILE: p16.kt
package p16

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in 1u.toInt()..l("h", 5) }
 return "$r $log" }

// FILE: p17.kt
package p17

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { n in java.util.Calendar.MONDAY..l("h", 5) }
 return "$r $log" }

// FILE: p18.kt
package p18

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = 0L; m in 1.toLong()..l("h", 5L) }
 return "$r $log" }

// FILE: p19.kt
package p19

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = 0L; m in Long.MAX_VALUE..l("h", 5L) }
 return "$r $log" }

// FILE: p20.kt
package p20

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = "a"; m in S + "d"..l("h", "z") }
 return "$r $log" }

// FILE: p21.kt
package p21

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = "a"; m in """b"""..l("h", "z") }
 return "$r $log" }

// FILE: p22.kt
package p22

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = "a"; m in "b${null}"..l("h", "z") }
 return "$r $log" }

// FILE: p23.kt
package p23

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = "a"; m in "b" + null..l("h", "z") }
 return "$r $log" }

// FILE: p24.kt
package p24

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = "a"; m in 'b'.toString()..l("h", "z") }
 return "$r $log" }

// FILE: p25.kt
package p25

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = "a"; m in " b".trimStart()..l("h", "z") }
 return "$r $log" }

// FILE: p26.kt
package p26

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = "a"; m in "b" + 'c' + 1L..l("h", "z") }
 return "$r $log" }

// FILE: p27.kt
package p27

enum class E { A, B }
var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val K = 1
const val S = "abc"
const val U = 1u
class Q { companion object { const val C = 1; val V = 1; @JvmField val J = 1; @JvmStatic val W = 1 } }
fun probe(): String { val n = 0; val r = run { val m = "a"; m in "b${1 < 2}"..l("h", "z") }
 return "$r $log" }

// FILE: p28.kt
package p28

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val U = 1u
fun probe(): String { val n = 0u; val r = n in 1u + 1u..l("h", 9u); return "$r $log" }

// FILE: p29.kt
package p29

var log = ""
fun <T> l(s: String, t: T): T { log += s; return t }
const val U = 1u
fun probe(): String { val n = 0u; val r = n in UInt.MAX_VALUE..l("h", 9u); return "$r $log" }

// FILE: main.kt
fun check(name: String, is_: String, wanted: String) { if (is_ != wanted) throw AssertionError("$name: $is_ instead of $wanted") }

fun box(): String {
    check("p0", "" + p0.probe(), "false ")
    check("p1", "" + p1.probe(), "false ")
    check("p2", "" + p2.probe(), "false ")
    check("p3", "" + p3.probe(), "false ")
    check("p4", "" + p4.probe(), "true h")
    check("p5", "" + p5.probe(), "false ")
    check("p6", "" + p6.probe(), "false ")
    check("p7", "" + p7.probe(), "false ")
    check("p8", "" + p8.probe(), "false h")
    check("p9", "" + p9.probe(), "false ")
    check("p10", "" + p10.probe(), "false h")
    check("p11", "" + p11.probe(), "false ")
    check("p12", "" + p12.probe(), "false ")
    check("p13", "" + p13.probe(), "false ")
    check("p14", "" + p14.probe(), "false ")
    check("p15", "" + p15.probe(), "false ")
    check("p16", "" + p16.probe(), "false ")
    check("p17", "" + p17.probe(), "false ")
    check("p18", "" + p18.probe(), "false ")
    check("p19", "" + p19.probe(), "false ")
    check("p20", "" + p20.probe(), "false ")
    check("p21", "" + p21.probe(), "false ")
    check("p22", "" + p22.probe(), "false h")
    check("p23", "" + p23.probe(), "false h")
    check("p24", "" + p24.probe(), "false ")
    check("p25", "" + p25.probe(), "false ")
    check("p26", "" + p26.probe(), "false ")
    check("p27", "" + p27.probe(), "false ")
    check("p28", "" + p28.probe(), "false ")
    check("p29", "" + p29.probe(), "false ")
    return "OK"
}
