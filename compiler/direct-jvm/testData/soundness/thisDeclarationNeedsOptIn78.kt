// K2: this declaration needs opt-in. Its usage must be marked with '@X' or '@OptIn(X::class)'
@RequiresOptIn annotation class X
@X open class S { fun me() = 2 }
@OptIn(X::class) fun make() = S()
fun f() = make().me()
