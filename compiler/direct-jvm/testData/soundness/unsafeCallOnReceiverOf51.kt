// K2: unsafe call on receiver of nullable type 'Nothing?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(s: String?): Int { while (true) { when (s) { null -> break; else -> {} } }; return s.length }
