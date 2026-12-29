// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M class C { companion object { fun g() = 1 }; class N; fun k(): C = this }
fun f() = C.g()
