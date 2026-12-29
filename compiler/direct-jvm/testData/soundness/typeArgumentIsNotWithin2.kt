// K2: type argument is not within its bounds: type parameter 'T (of fun <T : W<T>> T.wd)' must be subtype of 'W<W<*>>', but actual: 'W<*>'.
interface W<T>
fun W<W<*>>.test() { wd() }
fun <T : W<T>> T.wd() {}
@JvmName("foo") fun W<*>.wd() {}
