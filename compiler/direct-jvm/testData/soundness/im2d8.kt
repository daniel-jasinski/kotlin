// K2: unsafe call on receiver of nullable type 'O?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class O(val outer: O?, val n: Int) { fun m(): Int = 1 }
fun c() = true
fun f(p: O?): Int { var t = p; while (c()) { if (t != null) p.m(); t = O(null, 1) }; return 1 }
