// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
class H { annotation class M; @OptIn(M::class) fun f() = g() }
@M fun g() = 1
