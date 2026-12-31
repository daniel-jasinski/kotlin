package forms.asrtB
fun <T> aT(a: T, c: Int) = 1
fun <T> aT(a: kotlin.reflect.KFunction0<T>, c: Int) = 2
fun f() = aT({ println() }, 1)
fun g() = aT(::f, 1)
