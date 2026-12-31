// K2: platform declaration clash: The following declarations have the same JVM signature (of(Ljava/util/List;)I):
fun <A : CharSequence> of(x: List<A>) = 1
fun <A : Number> of(x: List<A>) = 2
