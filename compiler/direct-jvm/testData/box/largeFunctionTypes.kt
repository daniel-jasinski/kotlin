typealias F23 = (Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,Int,String) -> String
fun mk(k: String): F23 = { a0,a1,a2,a3,a4,a5,a6,a7,a8,a9,a10,a11,a12,a13,a14,a15,a16,a17,a18,a19,a20,a21,a22 -> "$a0$a21$a22$k" }
fun call(f: F23): String = f(0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,"z")
fun tst(x: Any): Boolean = x is Function23<*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*>
fun t22(x: Any): Boolean = x is Function22<*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*,*>
fun big(p0: Int,p1: Int,p2: Int,p3: Int,p4: Int,p5: Int,p6: Int,p7: Int,p8: Int,p9: Int,p10: Int,p11: Int,p12: Int,p13: Int,p14: Int,p15: Int,p16: Int,p17: Int,p18: Int,p19: Int,p20: Int,p21: Int, s: String): String = "$p0/$p21/$s"
class C(val z: Int) { fun m(p0: Long,p1: Long,p2: Long,p3: Long,p4: Long,p5: Long,p6: Long,p7: Long,p8: Long,p9: Long,p10: Long,p11: Long,p12: Long,p13: Long,p14: Long,p15: Long,p16: Long,p17: Long,p18: Long,p19: Long,p20: Long,p21: Long,p22: Long,p23: Long): Long = p0 + p23 + z; fun u(p0: Any?,p1: Any?,p2: Any?,p3: Any?,p4: Any?,p5: Any?,p6: Any?,p7: Any?,p8: Any?,p9: Any?,p10: Any?,p11: Any?,p12: Any?,p13: Any?,p14: Any?,p15: Any?,p16: Any?,p17: Any?,p18: Any?,p19: Any?,p20: Any?,p21: Any?,p22: Any?) { println("u$p1") } }
fun <T> gen(f: (T,T,T,T,T,T,T,T,T,T,T,T,T,T,T,T,T,T,T,T,T,T, T) -> T, x: T): T = f(x,x,x,x,x,x,x,x,x,x,x,x,x,x,x,x,x,x,x,x,x,x, x)
val prop: (Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?,Any?) -> Any? = { a0,a1,a2,a3,a4,a5,a6,a7,a8,a9,a10,a11,a12,a13,a14,a15,a16,a17,a18,a19,a20,a21,a22 -> a22 }

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    println(call(mk("k")))
    println(call(::big))
    println(tst(::big))
    println(tst(Any()))
    println((::big).name)
    val c = C(5)
    val r = c::m
    println(r(0L,1L,2L,3L,4L,5L,6L,7L,8L,9L,10L,11L,12L,13L,14L,15L,16L,17L,18L,19L,20L,21L,22L,23L))
    val q = C::m
    println(q(c, 0L,1L,2L,3L,4L,5L,6L,7L,8L,9L,10L,11L,12L,13L,14L,15L,16L,17L,18L,19L,20L,21L,22L,23L))
    println(c::m == c::m)
    println(::big == ::big)
    (c::u)(0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22)
    println(gen({ a0,a1,a2,a3,a4,a5,a6,a7,a8,a9,a10,a11,a12,a13,a14,a15,a16,a17,a18,a19,a20,a21,a22 -> a0 + a22 }, 4))
    println(gen({ a0,a1,a2,a3,a4,a5,a6,a7,a8,a9,a10,a11,a12,a13,a14,a15,a16,a17,a18,a19,a20,a21,a22 -> a0 + a22 }, "s"))
    println(prop(null,null,null,null,null,null,null,null,null,null,null,null,null,null,null,null,null,null,null,null,null,null,null))
    val n: F23? = null
    println(n?.let { call(it) })
    val expected = listOf(
        "021zk",
        "0/21/z",
        "true",
        "false",
        "big",
        "28",
        "28",
        "true",
        "true",
        "u1",
        "8",
        "ss",
        "null",
        "null",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
