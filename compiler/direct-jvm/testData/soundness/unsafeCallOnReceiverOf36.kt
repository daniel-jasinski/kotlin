// K2: unsafe call on receiver of nullable type 'Nothing?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class O(val n: Int) { fun g(a: Int) = n }; fun f(p: O?, q: O): Int { var x = p; val b = x != null; x = null; if (b) return x.n; return 1 }
