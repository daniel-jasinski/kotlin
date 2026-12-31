package forms.chaosD
fun g(f: () -> Unit) {}
fun f(x: Int): Int { g { while (true) { println(x) } }; return x }
