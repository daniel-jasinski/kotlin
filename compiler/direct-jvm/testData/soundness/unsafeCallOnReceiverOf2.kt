// K2: unsafe call on receiver of nullable type 'C?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class C { var m: Int? = 1 }
fun f(c: C?) { c?.m = 5; c.m }
