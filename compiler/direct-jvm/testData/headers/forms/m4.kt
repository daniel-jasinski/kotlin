package forms.m4
inline fun <reified T> k(a: T, b: (T) -> Int): Array<T> = arrayOf(a)
fun f() = k(null, { s: String? -> 1 })
