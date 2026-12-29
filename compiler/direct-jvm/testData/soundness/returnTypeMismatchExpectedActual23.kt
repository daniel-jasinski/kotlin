// K2: return type mismatch: expected 'String', actual 'Int'.
interface K; interface R : K; class C
context(c: C) fun R.t(): Int = 1
fun R.t(x: Int = 1): String = ""
context(c: C) fun f(r: R): String = r.t()
