// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun x(): Boolean = true
fun foo(p: String?): Int { while (true) { if (x()) p!!.length } ; return p.length }
