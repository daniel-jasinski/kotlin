// K2: expression cannot have a type of 'Array<Nothing>'.
fun <T> g(f: () -> T): List<Array<T>> = null!!
fun f() { val x = g { throw Exception() } }
