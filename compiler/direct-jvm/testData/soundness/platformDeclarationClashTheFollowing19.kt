// K2: platform declaration clash: The following declarations have the same JVM signature (f$g()V):
fun f(x: Int) { fun g() { }; g() }
fun `f$g`() { }
