// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
class H { fun f() { class M; g() } }
@M fun g() = 1
@OptIn(M::class) fun h() = g()
