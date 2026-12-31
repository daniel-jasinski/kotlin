// K2: cannot use 'Nothing' as reified type parameter.
inline fun <reified T> k(a: () -> T): T = a()
fun h() { k { throw Error() } }
