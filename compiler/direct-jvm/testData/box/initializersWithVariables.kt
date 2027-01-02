// WITH_STDLIB
// A property can take its type from an initializer that assigns variables of its own.
val top = run { var k = 1; k += 2; k }

class A(p: Int) {
    val assigned = run { val k: Int; if (p > 1) k = 2 else k = 3; k }
    val after = assigned + 1
    val sums = (1..p).map { i -> var s = 0; for (j in 1..i) s += j; s }
    val lambda = { var s = p; while (s < 10) s *= 2; s }
    val function = fun(): Int { var s = p; s++; return s }
    val inObject = object { var k = 1; init { k = 2; var j = 1; j++; k += j } }.k
    val lazily by lazy { var s = 1; s++; s }
    val last: Int
    init { last = sums.last() }

    companion object {
        val built = buildList { var s = 1; while (s < 4) { add(s); s++ } }
    }
}

fun box(): String {
    val a = A(3)
    val all = listOf(top, a.assigned, a.after, a.sums, a.lambda(), a.function(), a.inObject, a.lazily, a.last, A.built)
    return if ("$all" == "[3, 2, 3, [1, 3, 6], 12, 4, 4, 2, 6, [1, 2, 3]]") "OK" else "$all"
}
