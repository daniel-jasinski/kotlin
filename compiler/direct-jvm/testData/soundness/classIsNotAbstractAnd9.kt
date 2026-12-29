// K2: class 'C' is not abstract and does not implement abstract member:
interface I { context(a: Int) val x: Int }
class C : I { override val x get() = 1 }
