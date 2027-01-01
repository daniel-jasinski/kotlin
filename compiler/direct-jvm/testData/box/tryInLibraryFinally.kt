// WITH_STDLIB
// MODULE: lib
// FILE: Lib.kt
import java.io.Closeable
@JvmField val log = StringBuilder()
inline fun <T : Closeable?, R> T.using(block: (T) -> R): R {
    var thrown: Throwable? = null
    val result = try { block(this) } catch (t: Throwable) { thrown = t; null } finally {
        try { this?.close() } catch (t: Throwable) { log.append("c:${t.message};"); if (thrown == null) thrown = t }
    }
    if (thrown != null) throw thrown
    @Suppress("UNCHECKED_CAST") return result as R
}
inline fun nest(block: () -> Unit) {
    try { block() } finally { log.append("f1;"); try { log.append("in;"); try { error("x") } finally { log.append("f2;") } } catch (e: IllegalStateException) { log.append("x;") } finally { log.append("f3;") } }
}

// MODULE: main(lib)
// FILE: main.kt
import java.io.Closeable
class R(val fail: Boolean) : Closeable { override fun close() { log.append("close;"); if (fail) error("bad") } }
fun early(fail: Boolean): String { R(fail).using { return "early" } }
fun late(fail: Boolean): Int = R(fail).using { 5 }
fun loops(): Int { var n = 0; for (i in 0..3) { nest { if (i == 1) continue; if (i == 3) break; n += i } }; return n }
fun both(): Int { nest { R(true).using { return 7 } }; return 8 }
fun box(): String {
    val s = early(false) + early(true) + late(false) + runCatching { late(true) }.exceptionOrNull()?.message + loops() + both()
    val want = "earlyearly5bad27|close;close;c:bad;close;close;c:bad;" + "f1;in;f2;x;f3;".repeat(4) + "close;c:bad;f1;in;f2;x;f3;"
    return if ("$s|$log" == want) "OK" else "$s|$log"
}
