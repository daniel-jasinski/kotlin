// K2: this declaration needs opt-in. Its usage must be marked with '@O' or '@OptIn(O::class)'
fun interface S { @O fun f() }
@RequiresOptIn annotation class O
fun t() = S { }
