// K2: tailrec is prohibited on open and abstract members.
interface I { fun f(n: Int): Int }
open class A : I { override tailrec fun f(n: Int): Int = if (n == 0) 1 else f(n - 1) }
