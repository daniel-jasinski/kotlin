// K2: this declaration needs opt-in. Its usage must be marked with '@X' or '@OptIn(X::class)'
@RequiresOptIn annotation class X
@X interface S { fun a(s: S?) = 1 }
@OptIn(X::class) interface K : S
fun f(k: K) = k.a(null)
