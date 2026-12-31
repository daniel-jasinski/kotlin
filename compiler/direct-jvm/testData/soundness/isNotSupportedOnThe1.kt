// K2: 'Array<Nothing?>' is not supported on the JVM.
inline fun <reified T> k(a: T): Array<T> = arrayOf(a)
fun f() = k(null)
