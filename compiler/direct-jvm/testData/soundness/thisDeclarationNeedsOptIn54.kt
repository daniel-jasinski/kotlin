// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M fun g() = 1
@M var p = 1
fun f() { p = 2 }
