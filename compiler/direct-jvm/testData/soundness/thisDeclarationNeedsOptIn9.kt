// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M class C { class N; fun k(): C = this }
fun f(x: C.N) = 1
