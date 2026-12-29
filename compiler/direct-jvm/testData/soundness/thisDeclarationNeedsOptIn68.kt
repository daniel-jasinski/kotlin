// K2: this declaration needs opt-in. Its usage must be marked with '@A' or '@OptIn(A::class)'
@RequiresOptIn annotation class A
@A class C { class N { class M } }
fun f() = C.N.M()
