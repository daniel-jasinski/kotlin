// K2: platform declaration clash: The following declarations have the same JVM signature (f-Xg8y9IU(I)V):
@JvmInline value class I(val i: Int)
fun <T : I> f(x: T) {}
fun f(x: I) {}
