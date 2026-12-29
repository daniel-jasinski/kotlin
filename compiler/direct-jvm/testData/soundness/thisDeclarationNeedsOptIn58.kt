// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M fun interface F { fun g() }
@OptIn(M::class) fun h(f: F) { }
fun f() { h { } }
