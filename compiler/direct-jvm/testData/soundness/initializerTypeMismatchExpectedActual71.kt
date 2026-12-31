// K2: initializer type mismatch: expected 'S.C', actual 'C'.
open class S { class C }
fun f() { class C; object : S() { val c: C = C(); fun g(): S.C = c } }
