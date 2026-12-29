// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun t(x: String?) { var p = x; if (p != null) listOf(1).fold(0, { a, b -> p = null; a }).let { p.length } }
