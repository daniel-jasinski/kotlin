@RequiresOptIn annotation class M
@M fun f() = 1
@[OptIn(M::class)] val x = f()
@[Suppress("x") M] fun g() = f()
@M val y = @[OptIn(M::class)] g()
