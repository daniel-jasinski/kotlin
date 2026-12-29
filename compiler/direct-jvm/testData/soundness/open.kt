// K2: tailrec is prohibited on open and abstract members.
open class A { tailrec open fun f(n: Int): Int = f(n) }
