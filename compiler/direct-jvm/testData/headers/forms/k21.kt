package forms.k21
fun f(b: (Runnable) -> Unit) { b { println() }; b(::q) }
fun q() {}
