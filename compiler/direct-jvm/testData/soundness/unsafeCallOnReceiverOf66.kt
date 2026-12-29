// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(a: String?) { var x: Int? = null; x = a?.length; if (x != null) { a.length } }
