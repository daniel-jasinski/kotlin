// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M class C(val n: Int); class H(@property:M val c: Int)
fun f(h: H) = h.c
