// K2: overload resolution ambiguity between candidates:
interface K; interface R : K
context(c: K) fun t(): Int = 1
context(c: R) fun t(): String = ""
context(c: R) fun f(): String = t()
