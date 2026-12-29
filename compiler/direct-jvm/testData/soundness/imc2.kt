// K2: unsafe call on receiver of nullable type 'O?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class O(val outer: O?, val n: Int) { fun m(): Int = 1 }
fun c() = true
fun f(p: O?) { var o = p; val m = o != null; while (c()) { if (m) o.m(); o = null } }
