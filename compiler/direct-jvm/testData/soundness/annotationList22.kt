class C<T> { val x: C<out @[UnsafeVariance] T>? = null }
interface I<out T> { fun f(x: @[UnsafeVariance] T) }
interface J<out T> { fun f(x: @[Suppress("x")] T) }
