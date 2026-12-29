// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M fun g(): Int = 1
fun f() { val r = ::g; r() }
