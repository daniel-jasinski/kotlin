// K2: abstract member cannot be accessed directly.
interface I { fun m(x: Int) ; fun m(x: String) {} }
class C : I { override fun m(x: Int) { super.m(x) } }
