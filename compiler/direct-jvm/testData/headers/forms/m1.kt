package forms.m1
inline fun <reified T> k(a: () -> T, b: (T) -> Int): Array<T> = arrayOf(a())
fun f() = k({ throw Error() }, { s: String -> s.length })
fun g() = k({ throw Error() }, String::length)
