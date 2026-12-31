// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun box(): String { var x: String?; val r = java.io.StringReader("a\nb").buffered(); var o = 0; while (r.readLine().also { x = it } != null) o += x.length; return o.toString() }
