// K2: 'break' or 'continue' crosses a function or class boundary.
inline fun g(crossinline b: () -> Unit) { val r = Runnable { b() }; r.run() }
fun f(l: List<Int>) { for (i in l) { g { break } } }
