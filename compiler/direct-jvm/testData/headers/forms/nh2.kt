package forms.nh2
class O<T : Any>(val o: T?)
fun <T> f(a: MutableList<out T>) = O(a[0])
