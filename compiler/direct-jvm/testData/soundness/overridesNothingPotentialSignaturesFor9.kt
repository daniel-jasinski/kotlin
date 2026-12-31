// K2: 'f' overrides nothing. Potential signatures for overriding:
interface I<T, U : T> { fun <T : Number> f(x: T, u: U): T = x }
open class J<T> : I<T, T> { override fun <T : Number> f(x: T, u: @UnsafeVariance Nothing) = x }
