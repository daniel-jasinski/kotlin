package forms.nh1
class O<T>(val o: T?)
fun <T> f(a: MutableList<out T>) = O(a[0])
fun <T> g(a: MutableList<out T?>) = O(a[0])
fun g3(a: MutableList<out String?>) = O(a[0])
fun g2(a: Array<*>) = O(a[0])
fun <T> h(a: MutableList<in T>) = O(a[0])
