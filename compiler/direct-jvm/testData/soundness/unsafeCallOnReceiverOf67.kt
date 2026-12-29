// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(a: String?) { var x = a as? CharSequence; if (x != null) { a.length } }
