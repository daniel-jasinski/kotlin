// K2: smart cast to 'O' is impossible, because 'o' is a mutable property that could be mutated concurrently.
class O(val outer: O?, val n: Int) { fun m(): Int = 1 }
fun c() = true
class B { private var o: O? = null; fun f() { val m = o != null; if (m) o.m() } }
