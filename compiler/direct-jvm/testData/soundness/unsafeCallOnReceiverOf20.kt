// K2: unsafe call on receiver of nullable type 'List<Int>?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
class C(val l: List<List<Int>>, val a: Array<IntArray>, val o: C?)
fun f(c: C?) { val x = c?.l[0][1]; c?.a[0][1] = 2; c?.a[0][1]++; c?.o?.l[0][1]; c?.o?.a[1][1] += 2; c?.l[0].size }
