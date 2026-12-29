// K2: 'fun h(): Int' is deprecated. x.
@Deprecated("x", level = DeprecationLevel.ERROR) fun h() = 1
@Deprecated("x", level = DeprecationLevel.ERROR) fun g() = h()
