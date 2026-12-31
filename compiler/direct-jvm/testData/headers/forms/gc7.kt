package forms.gc7
open class S { open class C(val x: Int) }
fun f() = object : S() { inner class Z : C(1); val z = Z().x }
