// K2: unsafe call on receiver of nullable type 'List<Int>?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class C(val l: List<Int>)
fun f(c: C?) { val x = (c?.l)[0] }
