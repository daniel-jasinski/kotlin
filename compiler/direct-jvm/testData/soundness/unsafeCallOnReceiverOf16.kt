// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(c: String?) { if (c != null) { var s = c; while (s.length > 1) { s = s.drop(1) } } }
