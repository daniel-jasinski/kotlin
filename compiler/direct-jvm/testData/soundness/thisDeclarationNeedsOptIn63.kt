// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
class C { @M companion object { val x = 1 } }
fun f(): Any = C
