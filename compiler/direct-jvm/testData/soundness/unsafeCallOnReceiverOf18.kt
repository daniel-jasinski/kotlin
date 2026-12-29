// K2: unsafe call on receiver of nullable type 'C?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class C(val l: List<Int>, val m: MutableMap<String, Int>, val a: IntArray)
fun f(c: C?) { val x: Int? = c?.l[0]; c?.m["a"] = 1; c?.a[0]++; c?.a[1] += 3; c?.a[0]--; ++c.a[0] }
