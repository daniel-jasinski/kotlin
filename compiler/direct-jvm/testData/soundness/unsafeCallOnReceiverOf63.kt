// K2: unsafe call on receiver of nullable type 'S?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class S(var s: String?)
fun f(a: S?) { var x = a?.s; if (x != null) { a.hashCode(); a.s } }
