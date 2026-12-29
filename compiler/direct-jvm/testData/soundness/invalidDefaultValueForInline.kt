// K2: invalid default value for inline function parameter. Only lambdas, anonymous functions, and callable references are supported.
inline fun f(g: () -> Int, h: () -> Int = g) = h()
