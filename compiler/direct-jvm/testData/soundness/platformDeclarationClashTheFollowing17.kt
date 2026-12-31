// K2: platform declaration clash: The following declarations have the same JVM signature (getQ(Ljava/lang/Object;)I
val Any.q: Int get() = 1
val <T> T.q: Int get() = 2
val String.q: Int get() = 3
fun f() = "".q
