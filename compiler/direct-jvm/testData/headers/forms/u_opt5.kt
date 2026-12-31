package forms.u_opt5
@RequiresOptIn annotation class M
@M class C
@OptIn(M::class) fun f() { val x = C(); println(x) }
fun g() { @OptIn(M::class) var x = 1; x = 2; println(x) }
