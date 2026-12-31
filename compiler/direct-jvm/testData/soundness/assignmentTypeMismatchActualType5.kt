// K2: assignment type mismatch: actual type is 'O<String>', but 'O<String?>' was expected.
class O<T>(var o: T?)
fun f(a: MutableList<out String?>) { var o = O(a[0]); o = O<String>("") }
