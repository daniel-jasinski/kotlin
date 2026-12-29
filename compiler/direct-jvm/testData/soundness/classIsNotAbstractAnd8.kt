// K2: class 'C' is not abstract and does not implement abstract member:
interface I { context(a: Int) fun f(): Int }
class C : I { override fun f() = 1 }
