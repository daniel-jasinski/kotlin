// K2: 'Array<Nothing?>' is not supported on the JVM.
fun <T> g(f: () -> T): Array<T> = null!!
fun f() { g { null } }
