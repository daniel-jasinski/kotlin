package forms.oh4
open class B { fun f(x: Int = 1) {} }
class C : B() { companion object { @JvmStatic @JvmName("f\$default") fun g(c: B, x: Int, m: Int, a: Any?) {} } }
