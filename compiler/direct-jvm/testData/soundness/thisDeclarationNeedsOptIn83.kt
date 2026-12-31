// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
open class H { annotation class M }
class I : H() { @OptIn(M::class) fun f() = g() }
@M fun g() = 1
