// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call
fun f(s: String?): Int { while (true) { s.let { if (it != null) break; }; println(s) }; return s.length }
