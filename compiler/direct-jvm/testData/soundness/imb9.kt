// K2: smart cast to 'O' is impossible, because 'o' is a local variable that is mutated in a capturing closure.
class O(val outer: O?, val n: Int) { fun m(): Int = 1 }
fun c() = true
fun f(p: O?) { var o = p; val m = o != null; val g = { if (m) o.m() }; g(); o = null }
