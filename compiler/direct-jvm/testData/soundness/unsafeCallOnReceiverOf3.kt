// K2: unsafe call on receiver of nullable type 'Int?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class C { var n = 0; var m: Int? = 0; val v = 1 }
fun f(c: C?) { c?.m++ }
