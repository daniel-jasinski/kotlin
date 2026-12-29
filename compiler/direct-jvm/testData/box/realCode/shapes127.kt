// FILE: a4.kt
package a4

import kotlin.reflect.KProperty
class I<T, K>
class V(val v: Int)
operator fun <S1, V1> I<S1, V1>.getValue(o: S, desc: KProperty<*>): V1 = TODO()
operator fun <S2, V2> I<S2, V2>.setValue(o: S, desc: KProperty<*>, value: V2) {}
fun <T, K> c(g: (T) -> K): I<*, K> = TODO()
class S { var x: V by c(::V) }

// FILE: a6.kt
package a6

import kotlin.reflect.KProperty
class I<T, K>
class V(val v: Int)
operator fun <S1, V1> I<S1, V1>.getValue(o: S, desc: KProperty<*>): V1 = V(1) as V1
fun c(): I<out Int, V> = I<Int, V>()
class S { val x: V by c() }
fun box() = if (S().x.v == 1) "OK" else "no"

// FILE: a9.kt
package a9

import kotlin.reflect.KProperty
class I<T, K>
class V(val v: Int)
operator fun <S1, V1> I<S1, V1>.getValue(o: S, desc: KProperty<*>): V1 = V(1) as V1
fun <T> c(t: T): I<out T, V> = I<T, V>()
class S { val y = c(1); val x: V by y }
fun box() = if (S().x.v == 1) "OK" else "no"

// FILE: aa.kt
package aa

import kotlin.reflect.KProperty
class I<T, K>
class V(val v: Int)
class J<T, K> { operator fun getValue(o: S, desc: KProperty<*>): V = V(1) }
fun <T> c(t: T): J<out T, V> = J<T, V>()
class S { val x: V by c(1) }
fun box() = if (S().x.v == 1) "OK" else "no"

// FILE: c5.kt
package c5

abstract class P<K>
open class T<K : Any> : P<K>() { fun b(): K? = null }
interface B { fun b() }
fun f(): P<out B?> = T<B>()
fun box(): String { val w = f() as? T ?: return "no"; w.b()?.b(); return "OK" }

// FILE: di.kt
package di

val x = 1__0
val y = 1_0.0_1e1_0f
val z = .5e-1_0
fun box() = if (x == 10) "OK" else "no"

// FILE: e3.kt
package e3

class C { object Y { fun f() = "OK" } ; fun t() = Y.f() }
val Y = "x"
fun box() = C().t()

// FILE: e4.kt
package e4

class C { enum class Y { A } ; fun t() = Y.A.name + Y.valueOf("A") }
fun box() = if (C().t() == "AA") "OK" else "no"

// FILE: e9.kt
package e9

import java.io.File
fun box(): String { val File = 1; return if (java.io.File.separator.length == File) "OK" else "no" }

// FILE: ea.kt
package ea

import java.io.File
val String.File get() = 1
fun box() = if (File.separator.length == 1) "OK" else "no"

// FILE: box.kt
fun box(): String {
    a6.box().let { if (it != "OK") return "a6: $it" }
    a9.box().let { if (it != "OK") return "a9: $it" }
    aa.box().let { if (it != "OK") return "aa: $it" }
    c5.box().let { if (it != "OK") return "c5: $it" }
    di.box().let { if (it != "OK") return "di: $it" }
    e3.box().let { if (it != "OK") return "e3: $it" }
    e4.box().let { if (it != "OK") return "e4: $it" }
    e9.box().let { if (it != "OK") return "e9: $it" }
    ea.box().let { if (it != "OK") return "ea: $it" }
    return "OK"
}
