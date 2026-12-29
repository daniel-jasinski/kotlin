// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M class C
fun f() { @OptIn(M::class) val x: C? = null; println(x) }
