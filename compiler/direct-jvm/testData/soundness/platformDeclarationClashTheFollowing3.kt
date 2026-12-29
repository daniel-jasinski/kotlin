// K2: platform declaration clash: The following declarations have the same JVM signature (f(II)I):
context(a: Int, b: Int) fun f() = 1
context(a: Int) fun f(b: Int) = 2
