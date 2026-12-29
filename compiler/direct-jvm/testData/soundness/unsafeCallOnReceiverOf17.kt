// K2: unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
fun f(x: String?) { x!!; val y = x; y.length; var z = x; z.length; for (i in 1..2) { z = z?.drop(1) }; z.length }
