// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
@M class C
class D { @OptIn(M::class) private val c = C(); fun f() = c.hashCode() }
