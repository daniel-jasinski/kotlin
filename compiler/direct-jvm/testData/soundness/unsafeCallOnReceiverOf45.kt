// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(s: String?) = java.util.Arrays.asList(s)
fun g(s: String?) = f(s)[0].length
