// K2: cannot use 'Nothing' as reified type parameter.
inline fun <reified T> k(a: () -> T): Array<T> = arrayOf(a())
fun f() = k { throw Error() }
