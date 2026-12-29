// K2: return type mismatch: expected 'String', actual 'Int'.
interface K; interface R : K; class C
context(c: K) fun t(): Int = 1
context(c: R) fun t(x: Int = 1): String = ""
context(c: R) fun f(): String = t()
