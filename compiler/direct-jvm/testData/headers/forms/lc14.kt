package forms.lc14
fun f(x: Int = run { fun g(): Int { return 1 }
 g() }, y: Int = run { fun g(): Int { return 1 }
 g() }) { fun g(): Int { return 1 }
 g() }
