// K2: unsafe call on receiver of nullable type 'Pair<Int, Int>?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(x: Pair<Int, Int>?) { (val first) = x }
