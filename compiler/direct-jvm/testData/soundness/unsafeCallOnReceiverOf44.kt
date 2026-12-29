// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(): Boolean { val b = java.util.Arrays.asList(null, "a"); return b[0] == null && b[1].length == 1 }
fun box() = if (f() && java.util.Arrays.asList(null).size == 1) "OK" else "no"
