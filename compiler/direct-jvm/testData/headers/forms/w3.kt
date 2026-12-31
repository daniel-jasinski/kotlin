package forms.w3
inline fun <T> k(noinline a: (T) -> Nothing) = a
inline fun <T> k2(crossinline a: (T) -> Nothing) = { x: T -> a(x) }
inline fun g() = k<Int> { throw Error() }
