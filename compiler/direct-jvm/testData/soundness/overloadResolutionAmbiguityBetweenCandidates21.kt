// K2: overload resolution ambiguity between candidates:
class C
context(c: C) fun <T> t(x: T): Int = 1
fun <T> t(x: T): String = ""
context(c: C) fun f(): Int = t(1)
