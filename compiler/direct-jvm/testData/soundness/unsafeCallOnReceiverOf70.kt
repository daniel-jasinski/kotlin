// K2: unsafe call on receiver of nullable type 'Nothing?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun t(a: String?) { if (a == null || throw Exception()) { } else { a.length } }
