// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(d: String?): Int { val y: Int = d?.length ?: null!!; return d.length }
