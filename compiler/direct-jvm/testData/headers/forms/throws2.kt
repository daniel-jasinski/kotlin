package forms.throws2
class E : Exception()
interface I { @Throws(E::class) fun f(a: Int = 1): Int { return a }
  @Throws(E::class) suspend fun g(a: Int = 1): Int { return a }
  @Deprecated("x") fun h(a: Int = 1): Int = a
  @Deprecated("x") suspend fun i(a: Int = 1): Int = a
  @Deprecated("x") fun j(a: Int = 1): Int
  @Deprecated("x") suspend fun k(a: Int = 1): Int
  @Throws(E::class) fun l(a: Int = 1): Int }
