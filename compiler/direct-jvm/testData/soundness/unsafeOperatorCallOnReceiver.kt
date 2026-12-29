// K2: unsafe operator call on receiver of nullable type 'Int?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class C { var m: Int? = 1 }
fun f(c: C?) { var x: Int?; x = null; c?.m = 5.also { x = 1 }; x + 1 }
