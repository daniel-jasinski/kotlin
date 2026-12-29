// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun foo(p: String?): Int { throw Exception(); return p.length }
