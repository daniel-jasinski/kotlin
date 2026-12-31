// K2: unsafe call on receiver of nullable type 'Nothing?'. Consider using a safe call '?.' or non-null asserted cal
fun f(s: String?): Int { while (true) { val x = s ?: run { break }; if (x.length > 1) continue }; return s.length }
