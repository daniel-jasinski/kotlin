// FILE: a1.kt
package a1

enum class E { OK, ok; companion object { val ok = 1 } }
fun box() = if (E.Companion.ok == 1) "OK" else "no"

// FILE: a2.kt
package a2

enum class E { OK, ok; companion object { val ok get() = 1 } }
fun box() = if (E.Companion.ok == 1) "OK" else "no"

// FILE: a4.kt
package a4

class E { val ok = 2; companion object { val ok = 1 } }
fun box() = if (E().ok + E.ok == 3) "OK" else "no"

// FILE: a5.kt
package a5

enum class E { INSTANCE; companion object { const val X = 1 } }
fun box() = if (E.X == 1) "OK" else "no"

// FILE: a6.kt
package a6

enum class E { X; companion object { const val X = 1 } }
fun t() = E.X

// FILE: a8.kt
package a8

enum class E { `$VALUES`, B }
fun box() = if (E.values().size == 2) "OK" else "no"

// FILE: a9.kt
package a9

enum class E { A, B; companion object { var A = 1; lateinit var B: String } }
fun t() = 1

// FILE: c1.kt
package c1

import java.util.EnumMap
enum class E { A }
class F<P>(val data: EnumMap<out P, Any?>) where P : Enum<P>
fun t(n: F<*>) { n.data.get(E.A) }

// FILE: c2.kt
package c2

import java.util.EnumMap
enum class E { A }
class F<P>(val data: EnumMap<P, Any?>) where P : Enum<P>
fun t(n: F<*>) { n.data.get(E.A) }

// FILE: c3.kt
package c3

interface I
object A : I
class F<P : I>(val data: Map<out P, Any?>)
fun t(n: F<*>) { n.data.get(A) }

// FILE: c4.kt
package c4

enum class E { A }
fun t(n: Map<out Enum<*>, Any?>) { n.get(E.A) }

// FILE: c7.kt
package c7

enum class E { A }
class F<P : Enum<P>>(val data: Map<P, Any?>, val d2: List<P>)
fun t(n: F<*>) { n.data.get(E.A); n.d2.contains(E.A); n.d2.indexOf(E.A); n.data.containsKey(E.A) }

// FILE: c8.kt
package c8

enum class E { A }
class F<P : Enum<P>>(val data: java.util.HashMap<out P, Any?>)
fun t(n: F<*>) { n.data.get(E.A) }

// FILE: d3.kt
package d3

class D(val s: String) { operator fun getValue(r: String, p: Any) = r + s }
class H { val ok = run { "O".k }; val String.k by D("K") }

// FILE: d4.kt
package d4

class D(val s: String) { operator fun getValue(r: String, p: Any) = r + s }
class H { val String.k by D("K"); val ok = "O".k }
fun box() = H().ok

// FILE: d5.kt
package d5

class D(val s: String) { operator fun getValue(r: String, p: Any) = r + s }
class H { fun f() = "O".k; val ok = 1; val String.k by D("K") }
fun box() = H().f()

// FILE: d6.kt
package d6

class D(val s: String) { operator fun getValue(r: String, p: Any) = r + s }
class H { val f = { "O".k }; val String.k by D("K") }
fun box() = H().f()

// FILE: d7.kt
package d7

class D(val s: String) { operator fun getValue(r: String, p: Any) = r + s }
class H { val f = "O".k.length; val String.k get() = "OK" }
fun box() = if (H().f == 2) "OK" else "no"

// FILE: e1.kt
package e1

class A { val a = 1 }
fun f(x: A?): Int { if (x != null) return 1 else if (x != null) return x.a; return 2 }

// FILE: e3.kt
package e3

class A { val a = 1 }
fun f(x: A?): Int { if (x == null) { if (x is A) return x.a }; return 2 }
fun box() = "OK"

// FILE: e5.kt
package e5

class A { val a = 1 }
fun A?.f(): Int { if (this == null) { if (this != null) return this.a }; return 2 }
fun box() = "OK"

// FILE: e6.kt
package e6

class A { val a = 1 }
fun A?.f(): Int { if (this == null) { return this!!.a }; return 2 }
fun box() = "OK"

// FILE: e7.kt
package e7

class A { val a = 1 }
fun f(x: A?): Int = when { x != null -> 1; x != null -> x.a; else -> 3 }
fun box() = "OK"

// FILE: e8.kt
package e8

class A { val a = 1 }
fun f(): Int { val x: A? = null; if (x != null) return x.a; return 2 }
fun box() = "OK"

// FILE: f2.kt
package f2

import java.util.EnumMap
interface I
enum class E : I { A }
class F<P>(val data: EnumMap<out P, Any?>) where P : Enum<P>, P : I
fun t(n: F<*>) { val m = n.data; m.get(E.A) }

// FILE: f3.kt
package f3

interface I
enum class E : I { A }
class F<P>(val data: Map<P, Any?>) where P : Enum<P>, P : I
fun t(n: F<*>) { val m = n.data; m.get(E.A); n.data.get(E.A); n.data.containsKey(E.A) }

// FILE: f4.kt
package f4

interface I
enum class E : I { A }
class F<P>(val data: List<P>) where P : Enum<P>, P : I
fun t(n: F<*>) { val m = n.data; m.contains(E.A); n.data.indexOf(E.A) }

// FILE: f5.kt
package f5

import java.util.EnumMap
interface I
enum class E : I { A }
class F<P>(val data: EnumMap<P, Any?>) where P : Enum<P>, P : I
fun t(n: F<*>) { val m = n.data; m.get(E.A); n.data.get(E.A) }

// FILE: f6.kt
package f6

interface I
enum class E : I { A }
class F<P>(val data: HashMap<out P, Any?>) where P : Enum<P>, P : I
fun t(n: F<*>) { val m = n.data; m.get(E.A) }

// FILE: f8.kt
package f8

interface I
object A : I
class F<P>(val data: HashMap<out P, Any?>) where P : I
fun t(n: F<*>) { n.data.get(A) }

// FILE: box.kt
fun box(): String {
    a1.box().let { if (it != "OK") return "a1: $it" }
    a2.box().let { if (it != "OK") return "a2: $it" }
    a4.box().let { if (it != "OK") return "a4: $it" }
    a5.box().let { if (it != "OK") return "a5: $it" }
    a8.box().let { if (it != "OK") return "a8: $it" }
    d4.box().let { if (it != "OK") return "d4: $it" }
    d5.box().let { if (it != "OK") return "d5: $it" }
    d6.box().let { if (it != "OK") return "d6: $it" }
    d7.box().let { if (it != "OK") return "d7: $it" }
    e3.box().let { if (it != "OK") return "e3: $it" }
    e5.box().let { if (it != "OK") return "e5: $it" }
    e6.box().let { if (it != "OK") return "e6: $it" }
    e7.box().let { if (it != "OK") return "e7: $it" }
    e8.box().let { if (it != "OK") return "e8: $it" }
    return "OK"
}
