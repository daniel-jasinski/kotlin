package forms.nh3
class O<T : Any>(val o: T?)
fun g3(a: MutableList<out String?>) = O(a[0])
fun g2(a: Array<*>) = O(a[0])
fun <T> w(t: T?): T = t!!
fun h(a: MutableList<out String?>) = w(a[0])
fun <T> h2(a: MutableList<out T>) = w(a[0])
fun <T> v(t: T?): MutableList<T> = TODO()
fun h3(a: MutableList<out String?>) = v(a[0])
fun <T> h4(a: MutableList<out T>) = v(a[0])
fun <T> h5(a: MutableList<out T?>, b: MutableList<T>) { b.addAll(v(a[0])) }
