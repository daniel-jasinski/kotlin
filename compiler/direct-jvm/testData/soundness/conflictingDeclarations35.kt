// K2: conflicting declarations:
annotation class O(val i: I) { annotation class I(val s: String) }
val O = 1
@O(O.I("x")) class C
