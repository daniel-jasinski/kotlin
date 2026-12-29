// K2: suspend inline lambda parameters of non-suspend function type are not supported. Add 'noinline' or 'crossinline' modifier.
inline fun f(g: suspend () -> Unit) {}
