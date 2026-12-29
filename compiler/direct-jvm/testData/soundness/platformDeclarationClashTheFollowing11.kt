// K2: platform declaration clash: The following declarations have the same JVM signature (f()V)
fun interface F { fun invoke(x: Int): Int }
class C { @JvmOverloads fun f(x: Int = 1) {} ; fun f() {} }
