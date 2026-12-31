package forms.gc8
open class S { open class C(val x: Int) }
fun f() = object : S() { fun g() = object : C(2) { fun k() = x } }
