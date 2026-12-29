// K2: unsafe call on receiver of nullable type 'O?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class O(val outer: O?, val n: Int) { fun m(): Int = 1 }
fun c() = true
class B { var o: O? = null; fun f(p: O?): Int { o = p; if (o != null) p.m(); return 1 } }
