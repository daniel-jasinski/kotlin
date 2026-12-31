package forms.throws3
class E : Exception()
open class I { @Throws(E::class) open fun f(a: Int = 1): Int { return a }
  @Throws(E::class) open suspend fun g(a: Int = 1): Int { return a }
  @Throws(E::class) suspend fun g2(a: Int = 1): Int { return a }
  @Deprecated("x") open fun h(a: Int = 1): Int = a
  @Deprecated("x") open suspend fun i(a: Int = 1): Int = a
  @Deprecated("x") @JvmOverloads fun j(a: Int = 1): Int = a
  @Throws(E::class) @JvmOverloads fun k(a: Int = 1): Int = a
  companion object { @JvmStatic @Throws(E::class) fun m(a: Int = 1) = a
    @JvmStatic @Deprecated("x") fun n(a: Int = 1) = a } }
