package forms.lc17
fun f(x: Int) { fun g() {}; g() }
fun f(x: String) { fun g() {}; g() }
fun f(x: Long) { { fun g() {}; g() }() }
fun f(x: Char) { { fun g() {}; g() }() }
