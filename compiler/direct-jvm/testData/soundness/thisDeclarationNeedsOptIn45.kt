// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M class C
@OptIn(M::class) fun h(c: C?) = 1
fun f() { h(null) }
