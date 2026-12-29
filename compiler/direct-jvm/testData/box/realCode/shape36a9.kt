// FILE: q/a.kt
package q
private class Im(val a: Int)
fun Im(a: String): Any = Im(a.length)
fun <T> Im(a: List<T>): Any = Im(a.size)
// FILE: b.kt
import q.Im
fun box() = if (Im("abc").toString().startsWith("q.Im")) "OK" else "no"
