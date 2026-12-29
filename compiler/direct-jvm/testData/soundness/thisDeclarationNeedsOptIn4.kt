// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M class C { fun g() = 1 }
@OptIn(M::class) fun h() = C()
fun f() { h().g() }
