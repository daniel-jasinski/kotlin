// MODULE: library
// FILE: library.kt
package lib
inline fun loop(p: Int, f: () -> Boolean): Int { var n = 0; do { n++; if (f()) return n } while (p and 1 != 0); return -n }
inline fun early(p: Int, f: () -> String): String { if (p and 1 == 0) return "early"; return f() + "late" }
inline fun early2(p: Int, f: () -> String): String { if (p and 2 != 0) { return "two" + f() }; if (p and 4 != 0) throw IllegalStateException("four"); return f() + "rest" }
inline fun nest(p: Int, f: (Int) -> Unit) { if (p and 1 != 0) { f(1); if (p and 2 != 0) { f(2); if (p and 1 == 0) f(3) else f(4) }; f(5) } else { f(6); for (i in 0..2) { if (p and 4 == 0) continue; f(7) } }; f(8) }
inline fun changed(p: Int, f: (Int) -> Unit) { var q = p; if (q and 1 != 0) { q = 2; f(1) }; if (q and 2 != 0) f(2); while (q and 2 != 0) { q = 0; f(3) } }
inline fun forever(p: Int, f: () -> Boolean): Int { var n = 0; if (p and 1 != 0) { while (true) { n++; if (f()) return n } }; return 0 }
inline fun guard(p: Int, f: () -> Unit): String { try { if (p and 1 != 0) f() } finally { f() }; return "g" }
inline fun both(p: Int, q: Int = 3, s: String = "s$p", f: (String) -> Unit) { f("$p $q $s"); if (p and 1 != 0 && q and 1 != 0) f("and"); if (p and 1 != 0 || q and 2 != 0) f("or") }
inline fun value(p: Int): String = (if (p and 1 != 0) "a" else "b") + (if (p and 2 == 0) "c" else "d")

// MODULE: main(library)
// FILE: main.kt
import lib.*
fun told(): String { val out = StringBuilder(); var c = 0
    fun say(x: Any?) { out.append(x).append(' ') }
    c = 0; say(loop(1) { ++c == 4 }); c = 0; say(loop(0) { ++c == 4 }); c = 0; say(loop(3) { ++c == 2 })
    for (k in 0..1) { say(early(0) { "x" }); say(early(1) { "x" }); say(early(k) { "x" }) }
    say(early2(2) { "f" }); say(early2(0) { "f" }); try { say(early2(4) { "f" }) } catch (e: IllegalStateException) { say(e.message) }
    nest(0) { say(it) }; say("|"); nest(1) { say(it) }; say("|"); nest(3) { say(it) }; say("|"); nest(4) { say(it) }; say("|"); nest(7) { say(it) }; say("|")
    changed(0) { say(it) }; say("|"); changed(1) { say(it) }; say("|"); changed(2) { say(it) }; say("|")
    c = 0; say(forever(1) { ++c == 3 }); say(forever(0) { true }); say(guard(1) { say("in") }); say(guard(0) { say("in") })
    both(1) { say(it) }; both(0) { say(it) }; both(2, 2) { say(it) }; both(1, 1, "t") { say(it) }; say(value(0)); say(value(1)); say(value(2)); say(value(3))
    return out.toString() }
fun box(): String { val t = told().trim(); return if (t == "4 -1 2 early xlate early early xlate xlate twof frest four 6 8 | 1 5 8 | 1 2 4 5 8 | 6 7 7 7 8 | 1 2 4 5 8 | | 1 2 3 | 2 3 | 3 0 in in g in g 1 3 s1 and or 0 3 s0 or 2 2 s2 or 1 1 t and or bc ac bd ad") "OK" else t }
