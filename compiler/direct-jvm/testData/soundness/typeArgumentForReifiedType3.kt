// K2: type argument for reified type parameter 'T' was inferred to the intersection of ['CharSequence' & 'Comparabl
inline fun <reified T : CharSequence> mk(): T = T::class.java.newInstance()
fun y(b: Boolean): Comparable<String>? = mk()
