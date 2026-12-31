package forms.w1
inline fun <reified T> f(a: T): (T) -> String { println(T::class); return { throw Error() } }
