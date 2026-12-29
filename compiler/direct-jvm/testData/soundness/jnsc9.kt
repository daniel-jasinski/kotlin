// K2: unsafe call on receiver of nullable type 'O?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class O(val n: Int); fun f(p: O?): Int { var x = p; if (x?.n?.plus(run { x = null; 1 }) != null) return x.n; return 1 }
