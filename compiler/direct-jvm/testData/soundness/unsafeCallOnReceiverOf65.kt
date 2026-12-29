// K2: unsafe call on receiver of nullable type 'Nothing?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(a: String?): Int { if (a !is Any) { return a.length }; return 1 }
