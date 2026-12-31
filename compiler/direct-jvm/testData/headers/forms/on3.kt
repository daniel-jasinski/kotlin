package forms.on3
annotation class O(val i: Array<I>) { annotation class I(val s: String) }
@O([O.I("x"), O.I(s = "y")]) class C
@O(i = arrayOf(O.I("x"))) fun f() {}
