// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(x: String?) { var c = x; c = "a"; try { c = null; c = "b" } catch (e: Exception) { c.length } }
