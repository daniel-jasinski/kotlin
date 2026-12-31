// WITH_STDLIB
inline fun twice(log: StringBuilder, b: (Int) -> Unit) {
    log.append('<')
    try { b(1); b(2) } finally { log.append('>') }
}

inline fun <T> after(x: String, b: () -> T): String = x + b()

class Pair2(val s: String, val n: Int)

fun labels(l: List<Int>): String {
    val r = StringBuilder()
    outer@ for (i in l) {
        l.forEach {
            if (it == 2) return@forEach
            if (it == 4) continue@outer
            if (i == 5) break
            r.append(i).append(it).append(' ')
        }
        r.append('|')
    }
    return r.toString()
}

fun finallyBlocks(): String {
    val r = StringBuilder()
    for (i in 1..4) {
        try {
            twice(r) {
                if (i == 2) continue
                if (i == 3 && it == 2) break
                r.append(i).append(it)
            }
        } finally { r.append("f") }
        r.append("e")
    }
    return r.toString()
}

fun loadedStack(): String {
    var r = "s"
    for (i in 1..5) {
        r += "x" + after("p") { if (i == 2) continue; if (i == 4) break; i } + Pair2("q", run { if (i == 3) continue; i }).n
    }
    return r
}

fun elvis(l: List<String?>): Int {
    var n = 0
    for (s in l) {
        val t = s ?: run { n += 10; continue }
        n += t.length
    }
    return n
}

fun assigned(l: List<Int>): Int {
    val r: Int
    while (true) { l.apply { r = size; break } }
    return r
}

fun postTest(): Int {
    var i = 0
    do {
        i++
        run { if (i < 3) continue }
        synchronized(Unit) { if (i == 5) break }
    } while (i < 10)
    return i
}

fun box(): String {
    labels(listOf(1, 2, 3, 4, 5)).let { if (it != "11 13 21 23 31 33 41 43 ") return it }
    finallyBlocks().let { if (it != "<1112>fe<>f<31>f") return it }
    loadedStack().let { if (it != "sxp11") return it }
    elvis(listOf("a", null, "bcd")).let { if (it != 14) return "elvis $it" }
    assigned(listOf(1, 2)).let { if (it != 2) return "assigned $it" }
    postTest().let { if (it != 5) return "do-while $it" }
    return "OK"
}
