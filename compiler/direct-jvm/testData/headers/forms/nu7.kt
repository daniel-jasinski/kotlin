package forms.nu7
class S<T>; class H; class K<T>
fun <T : Any, X : Any> S<Any>.oc(i: T, h: H, s: K<T>, t: (T) -> X, b: H.() -> Unit = {}, o: (suspend S<T>.() -> Unit)? = null): Map<T, X> = TODO()
fun <T : Any> S<Any>.oc(i: T, h: H, s: K<T>, b: H.() -> Unit = {}, o: (suspend S<T>.() -> Unit)? = null): Map<T, T> = oc(i = i, h = h, s = s, t = { it }, b = b, o = o)
fun <T : Any, X : Any> S<Any>.oc(i: T, t: (T) -> X, b: H.() -> Unit = {}, o: (suspend S<T>.() -> Unit)? = null): Map<T, X> = TODO()
