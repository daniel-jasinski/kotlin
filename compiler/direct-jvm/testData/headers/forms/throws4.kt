package forms.throws4
class E : Exception()
@Throws(E::class) fun f(a: Int = 1): Int { return a }
@Throws(E::class) suspend fun g(a: Int = 1): Int { return a }
@Deprecated("x") fun h(a: Int = 1): Int = a
@Deprecated("x") suspend fun i(a: Int = 1): Int = a
@Deprecated("x") @Throws(E::class) inline fun j(a: Int = 1, b: () -> Unit): Int { b(); return a }
@Throws(E::class) suspend inline fun k(a: Int = 1, b: () -> Unit): Int { b(); return a }
@Throws(E::class) inline fun <reified T> l(a: Int = 1): String = "$a" + T::class
@get:Throws(E::class) val p: Int get() = 1
val q: Int @Throws(E::class) get() = 1
@Deprecated("x") val r: Int get() = 1
