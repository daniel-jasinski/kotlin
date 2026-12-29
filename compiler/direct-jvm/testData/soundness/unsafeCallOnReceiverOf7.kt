// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(x: String?) { var c = x; c = "a"; c?.let { c = null }; c.length }
