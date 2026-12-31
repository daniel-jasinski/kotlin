package forms.throws1
class E : Exception()
class A @Throws(E::class) constructor(val a: String, val b: Int = 0)
class B @Throws(E::class) constructor(val a: String = "", val b: Int = 0)
class C(val z: Int) { @Throws(E::class) constructor(s: String, q: Int = 1) : this(q) }
class D @Throws(E::class) @JvmOverloads constructor(val a: String = "", val b: Int = 0)
@JvmInline value class V @Throws(E::class) constructor(val s: String)
class W @Throws(E::class) constructor(val s: V, val t: Int = 1)
sealed class S @Throws(E::class) constructor(val t: Int = 1)
class P @Throws(E::class) private constructor(val t: Int = 1) { companion object { fun m() = P() } }
enum class N @Throws(E::class) constructor(val t: Int = 1) { X }
class I @Deprecated("x") constructor(val a: Int = 1)
inline fun <R> q(f: () -> R) = f()
class IL @Throws(E::class) constructor(val f: () -> Unit)
