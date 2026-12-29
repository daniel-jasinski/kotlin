// K2: expression cannot have a type of 'Array<Nothing>'.
fun <T> g(f: () -> T): List<Array<T>> = null!!
fun f() { g { throw Exception() } }
