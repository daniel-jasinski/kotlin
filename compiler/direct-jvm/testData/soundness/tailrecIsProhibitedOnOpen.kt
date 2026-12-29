// K2: tailrec is prohibited on open and abstract members.
open class C { tailrec open fun f(x: Int): Int = if (x == 0) 0 else f(x - 1) }
