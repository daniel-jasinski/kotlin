// K2: platform declaration clash: The following declarations have the same JVM signature (f$c_d()V):
fun f() { fun `c d`() {}; fun `c-d`() {}; `c d`(); `c-d`() }
