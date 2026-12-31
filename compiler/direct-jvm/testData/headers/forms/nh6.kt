package forms.nh6
class O<T>(var o: T?)
fun f(a: MutableList<out String?>) { val x = a[0]; var o = O(x); o = O<String>("") }
