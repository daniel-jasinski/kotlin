@RequiresOptIn annotation class M
@[M Suppress("x")] fun f() = 1
val x = f()
