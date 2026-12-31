// WITH_STDLIB
// FILE: m1a.kt
package m1
interface R { val f: Boolean; val n: Int; fun c(): String }
interface A<T> { fun u(t: T): String; fun c(): String }
inline fun A<Unit>.asR(n: Int = 5, crossinline f: () -> Boolean = { false }): R { return object : R { override fun c() = this@asR.c() + u(Unit); override val f: Boolean get() = f(); override val n: Int get() = n } }
// FILE: m1b.kt
package m1
fun A<Unit>.z(n: Int, f: () -> Boolean) = asR(n, f)
fun probe(): String { val a = object : A<Unit> { override fun u(t: Unit) = "u"; override fun c() = "c" }; val r = a.z(7) { true };  return r.c() + r.f + r.n }
// FILE: m2a.kt
package m2
interface R { val f: Boolean; val n: Int; fun c(): String }
interface A<T> { fun u(t: T): String; fun c(): String }
inline fun A<Unit>.asR(n: Int = 5, crossinline f: () -> Boolean): R { return object : R { override fun c() = this@asR.c() + u(Unit); override val f: Boolean get() = f(); override val n: Int get() = n } }
// FILE: m2b.kt
package m2
fun A<Unit>.z(n: Int, f: () -> Boolean) = asR(n, f)
fun probe(): String { val a = object : A<Unit> { override fun u(t: Unit) = "u"; override fun c() = "c" }; val r = a.z(7) { true };  return r.c() + r.f + r.n }
// FILE: m3a.kt
package m3
interface R { val f: Boolean; val n: Int; fun c(): String }
interface A<T> { fun u(t: T): String; fun c(): String }
inline fun A<Unit>.asR(n: Int = 5, crossinline f: () -> Boolean = { false }): R { return object : R { override fun c() = this@asR.c() + u(Unit); override val f: Boolean get() = f(); override val n: Int get() = n } }
// FILE: m3b.kt
package m3
inline fun A<Unit>.z(n: Int, crossinline f: () -> Boolean = { true }) = asR(n, f)
fun probe(): String { val a = object : A<Unit> { override fun u(t: Unit) = "u"; override fun c() = "c" }; val r = a.z(7) { true };  return r.c() + r.f + r.n }
// FILE: m4a.kt
package m4
interface R { val f: Boolean; val n: Int; fun c(): String }
interface A<T> { fun u(t: T): String; fun c(): String }
inline fun A<Unit>.asR(n: Int = 5, crossinline f: () -> Boolean = { false }): R { return object : R { override fun c() = this@asR.c() + u(Unit); override val f: Boolean get() = f(); override val n: Int get() = n } }
// FILE: m4b.kt
package m4
inline fun A<Unit>.z(n: Int, noinline f: () -> Boolean = { true }) = asR(n, f)
fun probe(): String { val a = object : A<Unit> { override fun u(t: Unit) = "u"; override fun c() = "c" }; val r = a.z(7) { true };  return r.c() + r.f + r.n }
// FILE: m5a.kt
package m5
interface R { val f: Boolean; val n: Int; fun c(): String }
interface A<T> { fun u(t: T): String; fun c(): String }
inline fun A<Unit>.asR(n: Int = 5, crossinline f: () -> Boolean = { false }): R { return object : R { override fun c() = this@asR.c() + u(Unit); override val f: Boolean get() = f(); override val n: Int get() = n } }
// FILE: m5b.kt
package m5
inline fun A<Unit>.z(n: Int, crossinline f: () -> Boolean = { true }) = asR(n, f)
inline fun A<Unit>.y(n: Int, crossinline f: () -> Boolean) = z(n, f)
fun A<Unit>.v(n: Int, f: () -> Boolean) = y(n, f).f
fun probe(): String { val a = object : A<Unit> { override fun u(t: Unit) = "u"; override fun c() = "c" }; val r = a.z(7) { true };  return r.c() + r.f + r.n }
// FILE: m6a.kt
package m6
interface R { val f: Boolean; val n: Int; fun c(): String }
interface A<T> { fun u(t: T): String; fun c(): String }
inline fun A<Unit>.asR(n: Int = 5, crossinline f: () -> Boolean = { false }): R { return object : R { override fun c() = this@asR.c() + u(Unit); override val f: Boolean get() = f(); override val n: Int get() = n } }
// FILE: m6b.kt
package m6
inline fun A<Unit>.z(n: Int, crossinline f: () -> Boolean = { true }) = asR(n) { f() }
fun probe(): String { val a = object : A<Unit> { override fun u(t: Unit) = "u"; override fun c() = "c" }; val r = a.z(7) { true };  return r.c() + r.f + r.n }
// FILE: main.kt
fun box(): String {
    check(m1.probe() == "cutrue7")
    check(m2.probe() == "cutrue7")
    check(m3.probe() == "cutrue7")
    check(m4.probe() == "cutrue7")
    check(m5.probe() == "cutrue7")
    check(m6.probe() == "cutrue7")
    return "OK"
}
