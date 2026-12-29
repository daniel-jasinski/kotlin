// K2: unsafe call on receiver of nullable type 'Double?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(d: Double?): Int { if (d?.equals(1.0) ?: null!!) return 1; return d.compareTo(2.0) }
