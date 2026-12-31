// K2: this declaration needs opt-in. Its usage must be marked with '@X' or '@OptIn(X::class)'
@RequiresOptIn annotation class X
@X class Z
class A { class X }
fun A.X.f() { println(Z()) }
