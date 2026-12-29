// K2: overload resolution ambiguity between candidates:
class C; class D
context(c: C, d: D) fun t(): Int = 1
context(c: C) fun t(): String = ""
context(c: C, d: D) fun f(): Int = t()
