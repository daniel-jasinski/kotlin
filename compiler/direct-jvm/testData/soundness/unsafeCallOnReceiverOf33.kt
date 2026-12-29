// K2: unsafe call on receiver of nullable type 'O?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class O(val n: Int) { fun g(a: Int) = n }; fun f(p: O?, q: O): Int { var x = p; when (x) { run { x = null; q } -> return x.n; else -> return 1 } }
