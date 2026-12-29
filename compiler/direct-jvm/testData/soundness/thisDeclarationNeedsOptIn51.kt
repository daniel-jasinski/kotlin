// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M class C(val x: Int)
@OptIn(M::class) fun h(f: (C) -> Unit) = f(C(1))
fun f() = h { println(1) }
