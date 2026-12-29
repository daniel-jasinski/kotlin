// FILE: Pe.java
public interface Pe { Pe[] getCh(); }
// FILE: a.kt
interface Ke : Pe; class Va : Ke { override fun getCh(): Array<Pe> = arrayOf() }
class Qe(val s: Ke?) : Ke { override fun getCh(): Array<Pe> = arrayOf(Va()) }
inline fun <reified T : Pe> Pe.goc(): T? { for (c in getCh()) if (c is T) return c; return null }
fun m(e: Ke): Boolean { val q = when (e) { is Qe -> e.s ?: e; is Va -> e.goc<Qe>() ?: e; else -> e }
 val l = q as? Va ?: q.goc(); if (l != null) { return true }; return false }
fun box() = if (m(Qe(null))) "OK" else "no"
