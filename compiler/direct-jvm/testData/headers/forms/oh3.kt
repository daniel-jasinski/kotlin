package forms.oh3
open class B { fun f(x: Int = 1) {} }
class C : B() { @JvmName("f\$default") fun g(c: B, x: Int, m: Int, a: Any?) {} }
