// K2: unsafe call on receiver of nullable type 'Double?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(d: Double?) = d.compareTo(2.0) ?: 1
