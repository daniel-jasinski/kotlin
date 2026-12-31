package forms.lc8
fun f() { fun g() {}; g() }
val f: Int get() { fun g() {}; g(); return 1 }
class D { fun f() { fun g() {}; g() }; fun Int.f() { fun g() {}; g() } }
