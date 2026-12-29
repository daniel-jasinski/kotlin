// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
open class B { @M fun g() = 1 }
class D : B() 
fun f() = D().g()
