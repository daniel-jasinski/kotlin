// K2: this declaration needs opt-in. Its usage must be marked with '@M' or '@OptIn(M::class)'
@RequiresOptIn annotation class M
class C @M constructor(val x: Int) { constructor() : this(1) }
fun f() = C(1)
