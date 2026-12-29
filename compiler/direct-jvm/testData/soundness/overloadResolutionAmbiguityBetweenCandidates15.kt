// K2: overload resolution ambiguity between candidates:
class C
context(c: C) fun t(): Int = 1
fun t(): String = ""
context(c: C) fun f(): String = t()
