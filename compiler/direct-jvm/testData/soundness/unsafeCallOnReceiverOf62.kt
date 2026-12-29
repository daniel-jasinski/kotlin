// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(x: String?): Int { var s = ""; s = x ?: null!!; return x.length }
