// K2: platform declaration clash: The following declarations have the same JVM signature (q(Ljava/lang/Object;)V)
fun <T, R> q(x: T) {}
fun <R> q(x: Any?) {}
