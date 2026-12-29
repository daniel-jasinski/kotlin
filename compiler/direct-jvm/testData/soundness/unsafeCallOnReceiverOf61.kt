// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(x: String?): Int { val s: String = x ?: null!!; return x.length }
