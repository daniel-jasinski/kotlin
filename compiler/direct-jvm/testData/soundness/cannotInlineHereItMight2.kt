// K2: cannot inline 'g: () -> Int' here: it might contain non-local returns. Add 'crossinline' modifier to parameter declaration 'g: () -> Int'.
inline fun f(g: () -> Int, h: () -> Int = { g() }) = h()
