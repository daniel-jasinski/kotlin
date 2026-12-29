// K2: unsafe call on receiver of nullable type 'Nothing?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(x: String?): Any? { if (x == null) { return x.length }; return false }
