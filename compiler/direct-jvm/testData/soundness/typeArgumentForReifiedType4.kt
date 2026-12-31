// K2: type argument for reified type parameter 'T' was inferred to the intersection of ['CharSequence' & 'U (of fun
inline fun <reified T : CharSequence> mk(): T = T::class.java.newInstance()
inline fun <reified U : Any> y(b: Boolean): U? = mk()
