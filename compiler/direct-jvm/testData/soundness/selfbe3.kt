// K2: unsafe call on receiver of nullable type 'Nothing?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class O(val n: Int); fun f(p: O?, q: O): Int { var x = p; val z = x?.n; x = null; if (z != null) return x.n; return 1 }
