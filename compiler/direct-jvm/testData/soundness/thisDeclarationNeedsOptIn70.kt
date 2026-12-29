// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
class P { @set:M var x: Int = 1 }
fun f(p: P) { p.x = 1 }
