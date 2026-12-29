// K2: 'fun g(x: Int): Int' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.ERROR) fun g(x: Int): Int = if (x > 0) g(x - 1) else 0
