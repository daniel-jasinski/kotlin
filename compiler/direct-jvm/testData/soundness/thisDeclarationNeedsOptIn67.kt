// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M object O
fun f(x: Any) = when (x) { O -> 1; else -> 2 }
