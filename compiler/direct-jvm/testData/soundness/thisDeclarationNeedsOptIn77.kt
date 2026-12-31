// K2: this declaration needs opt-in. Its usage must be marked with '@X' or '@OptIn(X::class)'
@RequiresOptIn annotation class X
@X open class S { val s = 1; fun me() = this }
@OptIn(X::class) class K : S()
fun k(k: K) = k.me()
