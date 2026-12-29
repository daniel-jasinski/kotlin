// K2: return type mismatch: expected 'String', actual 'Int'.
interface K; interface R : K; class C; class D
context(c: C, d: D) fun R.t(): Int = 1
context(c: C) fun R.t(x: Int = 1): String = ""
context(c: C, d: D) fun f(r: R): String = r.t()
