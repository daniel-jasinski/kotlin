// K2: cannot check for instance of erased type 'C<T (of fun <T> f)>'.
fun <T> f(x: Any): Int { class C; return when (x) { is C -> 1; else -> 2 } }
