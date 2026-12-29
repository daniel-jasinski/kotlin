// K2: this declaration needs opt-in. Its usage must be marked with '@K.M' or '@OptIn(K.M::class)'
class K { @RequiresOptIn annotation class M; @M fun g() = 1 }
annotation class M
@OptIn(M::class) fun f() = K().g()
