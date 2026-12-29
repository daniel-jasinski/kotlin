// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun t(a: String?): Int { try { a!!; return 1 } finally { a.length } }
