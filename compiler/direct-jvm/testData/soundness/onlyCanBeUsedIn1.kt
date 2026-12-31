// K2: only 'const val' can be used in constant expressions.
annotation class O(val i: Array<I>) { annotation class I(val s: String) }
@O([O.J("x")]) class C
