// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun foo(x: String?): Int { while (true) { if (x == null) return 1 }; return x.length }
