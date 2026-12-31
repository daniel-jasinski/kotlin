// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun box(): String { var x: String?; while (run { x = "a"; false }) { }; return x.length.toString() }
