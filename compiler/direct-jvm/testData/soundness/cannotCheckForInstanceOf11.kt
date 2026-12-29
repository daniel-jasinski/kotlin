// K2: cannot check for instance of erased type 'Array<T (of fun <T> f)>'.
inline fun <reified T> f(a: Any) = a is Array<T>
